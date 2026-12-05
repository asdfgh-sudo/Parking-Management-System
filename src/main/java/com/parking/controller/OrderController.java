package com.parking.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.parking.entity.*;
import com.parking.mapper.*;
import com.parking.service.ParkingBizService;
import com.parking.util.Msg;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@Controller
@RequestMapping("/order")
public class OrderController {

    @Autowired
    private ParkingOrderMapper orderMapper;
    @Autowired
    private ChargingRuleMapper ruleMapper;
    @Autowired
    private ParkingBizService bizService;

    // 订单列表
    @GetMapping("/list")
    public String orderList(Model model, Integer payStatus, String carNum) {
        LambdaQueryWrapper<ParkingOrder> wrapper = new LambdaQueryWrapper<>();
        if (payStatus != null) wrapper.eq(ParkingOrder::getPayStatus, payStatus);
        if (carNum != null && !carNum.isEmpty()) wrapper.like(ParkingOrder::getCarNum, carNum);
        wrapper.orderByDesc(ParkingOrder::getEnterTime);
        model.addAttribute("list", orderMapper.selectList(wrapper));
        return "order/list";
    }

    // 计算费用 + 结算缴费
    @GetMapping("/pay/{orderId}")
    public String payOrder(@PathVariable Integer orderId) {
        bizService.payOrder(orderId);
        return "redirect:/order/list";
    }

    // 收费规则页面（仅超级管理员可访问）
    @GetMapping("/rule")
    public String rulePage(Model model, HttpSession session) {
        // 非管理员访问收费规则页则跳转系统首页
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        if (loginUser == null || loginUser.getRoleId() != 1) {
            return "redirect:/index";
        }
        ChargingRule rule = ruleMapper.selectById(1);
        if (rule == null) {
            rule = new ChargingRule();
            rule.setFirstHourPrice(new BigDecimal("5.00"));
            rule.setPerHourPrice(new BigDecimal("2.00"));
            rule.setDayMaxPrice(new BigDecimal("20.00"));
            rule.setMonthPrice(new BigDecimal("300.00"));
            ruleMapper.insert(rule);
        }
        model.addAttribute("rule", rule);
        return "order/rule";
    }

    // 收费规则配置（仅超级管理员可操作）
    @PostMapping("/rule/update")
    public String updateRule(ChargingRule rule, HttpSession session) {
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        if (loginUser == null || loginUser.getRoleId() != 1) {
            return "redirect:/index";
        }
        ruleMapper.updateById(rule);
        return Msg.redirect("/order/rule", "收费规则已更新");
    }
}
