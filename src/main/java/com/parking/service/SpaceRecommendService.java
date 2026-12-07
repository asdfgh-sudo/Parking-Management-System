package com.parking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.parking.entity.ParkingCarRecord;
import com.parking.entity.ParkingSpace;
import com.parking.entity.SpaceReservation;
import com.parking.mapper.ParkingCarRecordMapper;
import com.parking.mapper.ParkingSpaceMapper;
import com.parking.mapper.SpaceReservationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能车位推荐与预约调度：
 * 1) 按「距入口距离 + 区域实时空闲率 + 未来时段预测空闲率」综合评分推荐最优车位（类比导航路线规划，规划的是"停哪"）；
 * 2) 基于「实时占用 + 未来已预约 + 历史入场活跃度」预测各区域未来 1/2/4 小时空闲率，供客户预约与管理员错峰调度。
 */
@Service
public class SpaceRecommendService {

    /** 综合评分权重：距离最近优先，区域空闲率次之，未来预测兜底 */
    private static final double W_DIST = 0.5;
    private static final double W_AREA = 0.3;
    private static final double W_PREDICT = 0.2;
    /** 距离评分基准：超过该距离的车位距离分归零 */
    private static final int MAX_DISTANCE_M = 300;

    /** 预约占用状态：0待入场、1已入场，均视为未来时段已被占用 */
    private static final List<Integer> RESERVED_STATUS = Arrays.asList(0, 1);

    @Autowired
    private ParkingSpaceMapper spaceMapper;
    @Autowired
    private SpaceReservationMapper reservationMapper;
    @Autowired
    private ParkingCarRecordMapper recordMapper;

    /** 单个推荐结果 */
    public static class RecommendItem {
        public Integer spaceId;
        public String spaceCode;
        public String areaType;
        public Integer distanceM;
        public double score;
        public String reason;

        public RecommendItem(Integer spaceId, String spaceCode, String areaType, Integer distanceM, double score, String reason) {
            this.spaceId = spaceId;
            this.spaceCode = spaceCode;
            this.areaType = areaType;
            this.distanceM = distanceM;
            this.score = score;
            this.reason = reason;
        }
    }

    /** 区域维度统计 */
    public static class AreaStat {
        public String areaType;
        public long total;
        public long free;
        public long occupied;
        public long reserved;
        public long fault;
        /** 当前空闲率 %（故障车位不计入可用） */
        public double freeRate;
        /** 未来 hoursAhead 小时预测空闲率 % */
        public double predictRate;

        public AreaStat(String areaType, long total, long free, long occupied, long reserved, long fault,
                        double freeRate, double predictRate) {
            this.areaType = areaType;
            this.total = total;
            this.free = free;
            this.occupied = occupied;
            this.reserved = reserved;
            this.fault = fault;
            this.freeRate = freeRate;
            this.predictRate = predictRate;
        }
    }

    /**
     * 全部区域当前状态 + 未来 2 小时预测（预约页、入场引导共用）
     */
    public Map<String, AreaStat> areaStats(int predictHours) {
        // 1. 区域 -> 车位列表
        Map<String, List<ParkingSpace>> grouped = spaceMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(ParkingSpace::getAreaType, LinkedHashMap::new, Collectors.toList()));

        // 2. 未来 predictHours 小时内各区域已预约车位数（含待入场+已入场）
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime horizon = now.plusHours(predictHours);
        Map<String, Long> reservedByArea = reservationMapper.selectList(new LambdaQueryWrapper<SpaceReservation>()
                        .in(SpaceReservation::getStatus, RESERVED_STATUS)
                        .lt(SpaceReservation::getStartTime, horizon))
                .stream()
                .collect(Collectors.groupingBy(r -> areaOf(r.getSpaceId()), Collectors.counting()));

        // 3. 历史入场活跃度修正：最近 7 天各小时入场量 → 未来时段高峰系数
        double activeFactor = activeFactor(now, horizon);

        Map<String, AreaStat> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<ParkingSpace>> e : grouped.entrySet()) {
            List<ParkingSpace> spaces = e.getValue();
            long total = spaces.size();
            long occupied = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 1).count();
            long reserved = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 3).count();
            // 故障车位不可用，不计入空闲，也不参与预测可用量
            long fault = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 2).count();
            long free = total - occupied - reserved - fault;
            double freeRate = total == 0 ? 0 : free * 100.0 / total;

            // 预测空闲率 = (区域车位 - 故障 - 当前占用 - 未来已预约×活跃系数) / 总车位
            long futureReserved = reservedByArea.getOrDefault(e.getKey(), 0L);
            double available = total - fault - occupied - futureReserved * activeFactor;
            if (available < 0) available = 0;
            double predictRate = total == 0 ? 0 : available * 100.0 / total;

            result.put(e.getKey(), new AreaStat(e.getKey(), total, free, occupied, reserved, fault, freeRate, predictRate));
        }
        return result;
    }

    /**
     * 空闲车位综合评分推荐，返回前 limit 名（推荐理由用于页面展示）
     */
    public List<RecommendItem> recommendFreeSpaces(int limit) {
        Map<String, AreaStat> stats = areaStats(2);
        List<ParkingSpace> freeSpaces = spaceMapper.selectList(new LambdaQueryWrapper<ParkingSpace>()
                .eq(ParkingSpace::getStatus, 0));

        List<RecommendItem> items = freeSpaces.stream().map(s -> {
            int dist = s.getDistanceM() == null ? 0 : s.getDistanceM();
            double distScore = Math.max(0, 100 - dist * 100.0 / MAX_DISTANCE_M);
            AreaStat area = stats.get(s.getAreaType());
            double areaScore = area == null ? 0 : area.freeRate;
            double predictScore = area == null ? 0 : area.predictRate;
            double score = distScore * W_DIST + areaScore * W_AREA + predictScore * W_PREDICT;

            String reason = "距入口 " + dist + "m"
                    + " · 所在区域空闲率 " + (area == null ? 0 : Math.round(area.freeRate)) + "%"
                    + " · 未来2h预计空闲 " + (area == null ? 0 : Math.round(area.predictRate)) + "%";
            return new RecommendItem(s.getSpaceId(), s.getSpaceCode(), s.getAreaType(), dist, score, reason);
        }).sorted(Comparator.comparingDouble((RecommendItem i) -> i.score).reversed())
          .limit(limit)
          .collect(Collectors.toList());
        return items;
    }

    /**
     * 错峰调度建议：比较各区域当前空闲率与整体均值，生成给管理员/收费员的引导文案
     */
    public List<String> shiftSuggestions() {
        Map<String, AreaStat> stats = areaStats(2);
        if (stats.isEmpty()) return Collections.emptyList();
        double avgFree = stats.values().stream().mapToDouble(s -> s.freeRate).average().orElse(0);
        List<String> suggestions = new ArrayList<>();
        for (AreaStat s : stats.values()) {
            if (s.freeRate >= avgFree + 10) {
                suggestions.add("「" + s.areaType + "」当前空闲率 " + Math.round(s.freeRate)
                        + "%（高于均值），建议引导入场车辆优先前往该区域");
            }
        }
        if (suggestions.isEmpty()) {
            suggestions.add("各区域占用分布均衡（均值空闲率 " + Math.round(avgFree) + "%），按距离推荐即可");
        }
        return suggestions;
    }

    // ==================== 内部工具 ====================

    /** 历史活跃度修正系数：未来时段小时平均入场量 相对 全天均值 的比值，区间 0.85~1.05 */
    private double activeFactor(LocalDateTime from, LocalDateTime to) {
        LocalDate since = from.toLocalDate().minusDays(6);
        List<ParkingCarRecord> records = recordMapper.selectList(new LambdaQueryWrapper<ParkingCarRecord>()
                .ge(ParkingCarRecord::getEnterTime, since.atStartOfDay()));
        if (records.isEmpty()) return 1.0;

        long totalHours = 24 * 7;
        long futureMinutes = Math.max(1, java.time.Duration.between(from, to).toMinutes());
        // 未来时段内覆盖到的每个小时的小时入场量
        List<Long> futureHourCounts = new ArrayList<>();
        for (int i = 0; i < futureMinutes / 60; i++) {
            LocalTime hour = from.plusHours(i).toLocalTime();
            futureHourCounts.add(records.stream()
                    .filter(r -> r.getEnterTime() != null && r.getEnterTime().toLocalTime().getHour() == hour.getHour())
                    .count());
        }
        double futureAvg = futureHourCounts.stream().mapToLong(Long::longValue).average().orElse(0);
        double dayAvg = records.size() * 1.0 / totalHours;
        if (dayAvg == 0) return 1.0;
        double factor = futureAvg / dayAvg;
        return Math.max(0.85, Math.min(1.05, factor));
    }

    /** 车位ID -> 区域（用于预约关联区域） */
    private String areaOf(Integer spaceId) {
        ParkingSpace s = spaceMapper.selectById(spaceId);
        return s == null ? "未知区域" : s.getAreaType();
    }
}
