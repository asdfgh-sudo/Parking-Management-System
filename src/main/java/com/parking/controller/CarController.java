package com.parking.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.parking.entity.*;
import com.parking.mapper.*;
import com.parking.service.ParkingBizService;
import com.parking.service.SpaceRecommendService;
import com.parking.util.Msg;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;

@Controller
@RequestMapping("/car")
public class CarController {

    @Autowired
    private ParkingCarRecordMapper recordMapper;
    @Autowired
    private ParkingSpaceMapper spaceMapper;
    @Autowired
    private ParkingOrderMapper orderMapper;
    @Autowired
    private ParkingBlacklistMapper blacklistMapper;
    @Autowired
    private SpaceReservationMapper reservationMapper;
    @Autowired
    private ParkingBizService bizService;
    @Autowired
    private SpaceRecommendService recommendService;

    // 车辆入场登记
    @PostMapping("/enter")
    public String carEnter(String carNum, Integer carType, HttpSession session) {
        // 黑名单校验
        if (blacklistMapper.selectOne(new LambdaQueryWrapper<ParkingBlacklist>()
                .eq(ParkingBlacklist::getCarNum, carNum)) != null) {
            return Msg.redirect("/car/record", "黑名单车辆，禁止入场");
        }

        // 1. 优先使用该车牌的有效预约车位（预约状态：0待入场）
        ParkingSpace space = null;
        SpaceReservation reservation = null;
        boolean hasReservationOrder = false;
        reservation = reservationMapper.selectOne(new LambdaQueryWrapper<SpaceReservation>()
                .eq(SpaceReservation::getCarNum, carNum)
                .eq(SpaceReservation::getStatus, 0)
                .last("limit 1"));
        if (reservation != null) {
            ParkingSpace reservedSpace = spaceMapper.selectById(reservation.getSpaceId());
            if (reservedSpace != null && reservedSpace.getStatus() == 3) {
                space = reservedSpace;
                // 预约转入场
                reservation.setStatus(1);
                reservationMapper.updateById(reservation);
                // 预约成功时已自动生成订单，入场不再重复创建
                hasReservationOrder = orderMapper.selectCount(new LambdaQueryWrapper<ParkingOrder>()
                        .eq(ParkingOrder::getReservationId, reservation.getReservationId())) > 0;
            }
        }

        // 2. 无有效预约则自动分配空闲车位
        if (space == null) {
            space = spaceMapper.selectOne(new LambdaQueryWrapper<ParkingSpace>()
                    .eq(ParkingSpace::getStatus, 0)
                    .last("limit 1"));
            if (space == null) return Msg.redirect("/car/record", "暂无空闲车位");
        }

        // 入场记录
        ParkingCarRecord record = new ParkingCarRecord();
        record.setCarNum(carNum);
        record.setCarType(carType);
        record.setEnterTime(LocalDateTime.now());
        record.setSpaceId(space.getSpaceId());
        SysUser user = (SysUser) session.getAttribute("loginUser");
        record.setOperator(user.getRealName());
        recordMapper.insert(record);

        // 车位状态更新
        space.setStatus(1);
        space.setCarNum(carNum);
        spaceMapper.updateById(space);

        // 生成订单（预约已自动生成订单时跳过；历史预约无订单时兜底创建，入场时间取预约开始时间）
        if (!hasReservationOrder) {
            ParkingOrder order = new ParkingOrder();
            order.setOrderNo(bizService.nextOrderNo());
            order.setCarNum(carNum);
            order.setEnterTime(reservation != null && reservation.getStartTime() != null
                    ? reservation.getStartTime() : LocalDateTime.now());
            order.setSpaceId(space.getSpaceId());
            order.setPayStatus(0);
            if (reservation != null) order.setReservationId(reservation.getReservationId());
            orderMapper.insert(order);
        }

        return Msg.redirect("/car/record", "车辆入场登记成功");
    }

    // 进出记录列表
    @GetMapping("/record")
    public String recordList(Model model, String carNum) {
        LambdaQueryWrapper<ParkingCarRecord> wrapper = new LambdaQueryWrapper<>();
        if (carNum != null && !carNum.isEmpty()) wrapper.like(ParkingCarRecord::getCarNum, carNum);
        wrapper.orderByDesc(ParkingCarRecord::getEnterTime);
        model.addAttribute("list", recordMapper.selectList(wrapper));
        // 智能推荐车位（入场引导）：距离最近 + 区域空闲率 + 未来2h预测
        model.addAttribute("recommendList", recommendService.recommendFreeSpaces(3));
        return "car/record";
    }
}
