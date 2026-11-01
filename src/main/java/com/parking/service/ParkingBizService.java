package com.parking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.parking.entity.ChargingRule;
import com.parking.entity.ParkingCarRecord;
import com.parking.entity.ParkingOrder;
import com.parking.entity.ParkingSpace;
import com.parking.mapper.ChargingRuleMapper;
import com.parking.mapper.ParkingCarRecordMapper;
import com.parking.mapper.ParkingOrderMapper;
import com.parking.mapper.ParkingSpaceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 停车业务公共服务：订单结算等逻辑，供管理员/收费员与客户自助共用
 */
@Service
public class ParkingBizService {

    @Autowired
    private ParkingOrderMapper orderMapper;
    @Autowired
    private ChargingRuleMapper ruleMapper;
    @Autowired
    private ParkingSpaceMapper spaceMapper;
    @Autowired
    private ParkingCarRecordMapper recordMapper;

    /**
     * 按收费规则计算 入场时间→出场时间 的费用（首小时 + 续时阶梯，单日封顶）
     */
    public BigDecimal calcAmount(LocalDateTime enterTime, LocalDateTime exitTime) {
        ChargingRule rule = ruleMapper.selectById(1);
        long minutes = Duration.between(enterTime, exitTime).toMinutes();
        if (minutes < 0) minutes = 0;
        long hours = (long) Math.ceil(minutes / 60.0);

        BigDecimal amount;
        if (hours <= 1) {
            amount = rule.getFirstHourPrice();
        } else {
            amount = rule.getFirstHourPrice()
                    .add(rule.getPerHourPrice().multiply(BigDecimal.valueOf(hours - 1)));
        }
        // 单日封顶
        if (amount.compareTo(rule.getDayMaxPrice()) > 0) amount = rule.getDayMaxPrice();
        return amount;
    }

    /**
     * 生成直观的数字订单号：yyyyMMdd + 当日4位流水，如 202610240001
     * synchronized 保证同一应用实例内并发下单不重复
     */
    public synchronized String nextOrderNo() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        // 当日已存在的最大订单号（新订单号均为日期开头，老 UUID 号不会命中）
        ParkingOrder max = orderMapper.selectOne(new LambdaQueryWrapper<ParkingOrder>()
                .likeRight(ParkingOrder::getOrderNo, today)
                .orderByDesc(ParkingOrder::getOrderNo)
                .last("limit 1"));
        int seq = 1;
        if (max != null && max.getOrderNo().length() > 8) {
            try {
                seq = Integer.parseInt(max.getOrderNo().substring(8)) + 1;
            } catch (NumberFormatException ignored) {
            }
        }
        return today + String.format("%04d", seq);
    }

    /**
     * 订单结算缴费：按收费规则计算费用，更新订单、释放车位、更新出场记录
     *
     * @param orderId 订单ID
     * @return true=结算成功；false=订单不存在或已支付
     */
    public boolean payOrder(Integer orderId) {
        ParkingOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getPayStatus() == 1) {
            return false;
        }

        // 已结算订单（如预约过期未入场的欠费订单，费用已按预约时间段算好）：
        // 直接确认支付，不再重算费用，也不释放车位（车位早已释放，避免误释放后续占用车辆）
        if (order.getExitTime() != null) {
            order.setPayStatus(1);
            order.setPayTime(LocalDateTime.now());
            orderMapper.updateById(order);
            return true;
        }

        // 正常结算：按 入场时间→当前时间 计费
        LocalDateTime now = LocalDateTime.now();
        BigDecimal amount = calcAmount(order.getEnterTime(), now);

        // 更新订单
        order.setExitTime(now);
        order.setParkDuration((int) Duration.between(order.getEnterTime(), now).toMinutes());
        order.setTotalAmount(amount);
        order.setPayStatus(1);
        order.setPayTime(now);
        orderMapper.updateById(order);

        // 释放车位（同时清空绑定的车牌号）
        spaceMapper.update(null, new LambdaUpdateWrapper<ParkingSpace>()
                .eq(ParkingSpace::getSpaceId, order.getSpaceId())
                .set(ParkingSpace::getStatus, 0)
                .set(ParkingSpace::getCarNum, null));

        // 更新出场记录
        recordMapper.update(null, new LambdaUpdateWrapper<ParkingCarRecord>()
                .eq(ParkingCarRecord::getCarNum, order.getCarNum())
                .isNull(ParkingCarRecord::getExitTime)
                .set(ParkingCarRecord::getExitTime, now));

        return true;
    }
}
