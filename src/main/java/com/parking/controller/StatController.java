package com.parking.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.parking.entity.ParkingBlacklist;
import com.parking.entity.ParkingOrder;
import com.parking.mapper.ParkingBlacklistMapper;
import com.parking.mapper.ParkingOrderMapper;
import com.parking.service.SpaceRecommendService;
import com.parking.util.Msg;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/stat")
public class StatController {

    @Autowired
    private ParkingOrderMapper orderMapper;
    @Autowired
    private ParkingBlacklistMapper blacklistMapper;
    @Autowired
    private SpaceRecommendService recommendService;

    // 数据统计首页
    @GetMapping("/index")
    public String statIndex(Model model) {
        // 今日订单数
        long todayOrder = orderMapper.selectCount(new LambdaQueryWrapper<ParkingOrder>()
                .ge(ParkingOrder::getEnterTime, LocalDate.now().atStartOfDay()));
        // 今日营收
        List<ParkingOrder> todayPaid = orderMapper.selectList(new LambdaQueryWrapper<ParkingOrder>()
                .eq(ParkingOrder::getPayStatus, 1)
                .ge(ParkingOrder::getPayTime, LocalDate.now().atStartOfDay()));
        BigDecimal todayIncome = todayPaid.stream()
                .map(ParkingOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 未支付订单数
        long unpaidCount = orderMapper.selectCount(new LambdaQueryWrapper<ParkingOrder>()
                .eq(ParkingOrder::getPayStatus, 0));
        // 累计订单数
        long totalOrder = orderMapper.selectCount(null);
        // 累计营收（全部已支付订单金额之和）
        List<ParkingOrder> allPaid = orderMapper.selectList(new LambdaQueryWrapper<ParkingOrder>()
                .eq(ParkingOrder::getPayStatus, 1));
        BigDecimal totalIncome = allPaid.stream()
                .map(ParkingOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // 今日订单明细
        List<ParkingOrder> todayList = orderMapper.selectList(new LambdaQueryWrapper<ParkingOrder>()
                .ge(ParkingOrder::getEnterTime, LocalDate.now().atStartOfDay())
                .orderByDesc(ParkingOrder::getEnterTime)
                .last("limit 20"));

        model.addAttribute("todayOrder", todayOrder);
        model.addAttribute("todayIncome", todayIncome);
        model.addAttribute("unpaidCount", unpaidCount);
        model.addAttribute("totalOrder", totalOrder);
        model.addAttribute("totalIncome", totalIncome);
        model.addAttribute("blackCount", blacklistMapper.selectCount(null));
        model.addAttribute("todayList", todayList);
        return "stat/index";
    }

    // 黑名单列表
    @GetMapping("/blacklist")
    public String blacklist(Model model) {
        model.addAttribute("list", blacklistMapper.selectList(null));
        return "stat/blacklist";
    }

    // 添加黑名单
    @PostMapping("/blacklist/add")
    public String addBlack(String carNum, String reason) {
        ParkingBlacklist black = new ParkingBlacklist();
        black.setCarNum(carNum);
        black.setReason(reason);
        blacklistMapper.insert(black);
        return Msg.redirect("/stat/blacklist", "黑名单添加成功");
    }

    // 移除黑名单
    @GetMapping("/blacklist/remove/{id}")
    public String removeBlack(@PathVariable Integer id) {
        blacklistMapper.deleteById(id);
        return "redirect:/stat/blacklist";
    }

    // 智能调度看板：区域实时占用 + 未来1/2/4小时预测 + 错峰建议
    @GetMapping("/schedule")
    public String schedule(Model model) {
        Map<String, SpaceRecommendService.AreaStat> s1 = recommendService.areaStats(1);
        Map<String, SpaceRecommendService.AreaStat> s2 = recommendService.areaStats(2);
        Map<String, SpaceRecommendService.AreaStat> s4 = recommendService.areaStats(4);

        // 组装 ECharts 数据（JSON 字符串直接嵌入页面）
        List<String> areas = new ArrayList<>(s2.keySet());
        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("areas", areas);
        chart.put("freeRate", areas.stream().map(a -> round1(s2.get(a).freeRate)).collect(Collectors.toList()));
        chart.put("predict1h", areas.stream().map(a -> round1(s1.get(a).predictRate)).collect(Collectors.toList()));
        chart.put("predict2h", areas.stream().map(a -> round1(s2.get(a).predictRate)).collect(Collectors.toList()));
        chart.put("predict4h", areas.stream().map(a -> round1(s4.get(a).predictRate)).collect(Collectors.toList()));
        List<Map<String, Object>> detail = new ArrayList<>();
        for (SpaceRecommendService.AreaStat a : s2.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("area", a.areaType);
            row.put("total", a.total);
            row.put("free", a.free);
            row.put("occupied", a.occupied);
            row.put("reserved", a.reserved);
            row.put("fault", a.fault);
            row.put("freeRate", round1(a.freeRate));
            row.put("predictRate", round1(a.predictRate));
            detail.add(row);
        }
        chart.put("detail", detail);
        try {
            model.addAttribute("chartData", new ObjectMapper().writeValueAsString(chart));
        } catch (JsonProcessingException e) {
            model.addAttribute("chartData", "{}");
        }
        model.addAttribute("detail", detail);
        model.addAttribute("suggestions", recommendService.shiftSuggestions());
        return "stat/schedule";
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
