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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 客户前端 Controller：客户首页、我的车辆、车位预约、我的订单
 * 仅允许客户角色(roleId=3)访问，拦截器已做角色分流
 */
@Controller
@RequestMapping("/customer")
public class CustomerController {

    private static final int ROLE_CUSTOMER = 3;

    @Autowired
    private UserVehicleMapper vehicleMapper;
    @Autowired
    private SpaceReservationMapper reservationMapper;
    @Autowired
    private ParkingSpaceMapper spaceMapper;
    @Autowired
    private ParkingOrderMapper orderMapper;
    @Autowired
    private ParkingBizService bizService;
    @Autowired
    private SpaceRecommendService recommendService;

    // ==================== 工具方法 ====================

    /** 获取当前登录客户，非客户角色返回 null */
    private SysUser currentUser(HttpSession session) {
        SysUser user = (SysUser) session.getAttribute("loginUser");
        if (user == null || user.getRoleId() != ROLE_CUSTOMER) {
            return null;
        }
        return user;
    }

    /** 当前客户名下所有车牌号 */
    private List<String> myCarNums(Integer userId) {
        return vehicleMapper.selectList(new LambdaQueryWrapper<UserVehicle>()
                        .eq(UserVehicle::getUserId, userId))
                .stream().map(UserVehicle::getCarNum).collect(Collectors.toList());
    }

    /** 车位统计 */
    private Map<String, Long> spaceCounts() {
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("free", spaceMapper.selectCount(new LambdaQueryWrapper<ParkingSpace>().eq(ParkingSpace::getStatus, 0)));
        map.put("occupied", spaceMapper.selectCount(new LambdaQueryWrapper<ParkingSpace>().eq(ParkingSpace::getStatus, 1)));
        map.put("fault", spaceMapper.selectCount(new LambdaQueryWrapper<ParkingSpace>().eq(ParkingSpace::getStatus, 2)));
        map.put("reserved", spaceMapper.selectCount(new LambdaQueryWrapper<ParkingSpace>().eq(ParkingSpace::getStatus, 3)));
        map.put("total", spaceMapper.selectCount(null));
        return map;
    }

    // ==================== 客户首页 ====================

    @GetMapping("/home")
    public String home(Model model, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";

        Map<String, Long> counts = spaceCounts();
        model.addAttribute("freeCount", counts.get("free"));
        model.addAttribute("occupiedCount", counts.get("occupied"));
        model.addAttribute("faultCount", counts.get("fault"));
        model.addAttribute("reservedCount", counts.get("reserved"));
        model.addAttribute("totalCount", counts.get("total"));
        model.addAttribute("vehicleCount", vehicleMapper.selectCount(
                new LambdaQueryWrapper<UserVehicle>().eq(UserVehicle::getUserId, user.getUserId())));
        model.addAttribute("pendingReserveCount", reservationMapper.selectCount(
                new LambdaQueryWrapper<SpaceReservation>()
                        .eq(SpaceReservation::getUserId, user.getUserId())
                        .eq(SpaceReservation::getStatus, 0)));
        return "customer/home";
    }

    // ==================== 我的车辆 ====================

    @GetMapping("/vehicle")
    public String vehiclePage(Model model, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";
        model.addAttribute("list", vehicleMapper.selectList(new LambdaQueryWrapper<UserVehicle>()
                .eq(UserVehicle::getUserId, user.getUserId())
                .orderByDesc(UserVehicle::getCreateTime)));
        return "customer/vehicle";
    }

    @PostMapping("/vehicle/add")
    public String vehicleAdd(String carNum, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";
        if (carNum == null || carNum.trim().isEmpty() || carNum.trim().length() > 20) {
            return Msg.redirect("/customer/vehicle", "车牌号不合法");
        }
        carNum = carNum.trim().toUpperCase();
        Long exist = vehicleMapper.selectCount(new LambdaQueryWrapper<UserVehicle>()
                .eq(UserVehicle::getUserId, user.getUserId())
                .eq(UserVehicle::getCarNum, carNum));
        if (exist > 0) {
            return Msg.redirect("/customer/vehicle", "该车牌已添加");
        }
        UserVehicle vehicle = new UserVehicle();
        vehicle.setUserId(user.getUserId());
        vehicle.setCarNum(carNum);
        vehicle.setCarType(1); // 客户添加车辆无需选择类型，固定为临时车
        vehicleMapper.insert(vehicle);
        return Msg.redirect("/customer/vehicle", "车辆添加成功");
    }

    @GetMapping("/vehicle/delete/{id}")
    public String vehicleDelete(@PathVariable Integer id, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";
        UserVehicle vehicle = vehicleMapper.selectById(id);
        if (vehicle != null && vehicle.getUserId().equals(user.getUserId())) {
            vehicleMapper.deleteById(id);
        }
        return "redirect:/customer/vehicle";
    }

    // ==================== 车位预约 ====================

    @GetMapping("/reserve")
    public String reservePage(Model model, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";

        // 车位ID -> 车位编号，用于预约记录展示
        List<ParkingSpace> allSpaces = spaceMapper.selectList(new LambdaQueryWrapper<ParkingSpace>()
                .orderByAsc(ParkingSpace::getAreaType)
                .orderByAsc(ParkingSpace::getSpaceCode));
        Map<Integer, String> spaceCodeMap = new HashMap<>();
        for (ParkingSpace s : allSpaces) {
            spaceCodeMap.put(s.getSpaceId(), s.getSpaceCode());
        }
        model.addAttribute("spaceCodeMap", spaceCodeMap);

        Map<String, Long> counts = spaceCounts();
        model.addAttribute("freeCount", counts.get("free"));
        model.addAttribute("occupiedCount", counts.get("occupied"));
        model.addAttribute("faultCount", counts.get("fault"));
        model.addAttribute("reservedCount", counts.get("reserved"));
        model.addAttribute("totalCount", counts.get("total"));
        model.addAttribute("vehicles", vehicleMapper.selectList(new LambdaQueryWrapper<UserVehicle>()
                .eq(UserVehicle::getUserId, user.getUserId())));
        // 我的预约（懒过期：待入场且已过结束时间的自动置为已过期并释放车位）
        List<SpaceReservation> reservations = reservationMapper.selectList(new LambdaQueryWrapper<SpaceReservation>()
                .eq(SpaceReservation::getUserId, user.getUserId())
                .orderByDesc(SpaceReservation::getCreateTime));
        LocalDateTime now = LocalDateTime.now();
        for (SpaceReservation r : reservations) {
            if (r.getStatus() == 0 && r.getEndTime().isBefore(now)) {
                r.setStatus(3);
                reservationMapper.updateById(r);
                // 释放车位（同时清空绑定的车牌号）
                spaceMapper.update(null, new LambdaUpdateWrapper<ParkingSpace>()
                        .eq(ParkingSpace::getSpaceId, r.getSpaceId())
                        .set(ParkingSpace::getStatus, 0)
                        .set(ParkingSpace::getCarNum, null));
                // 预约过期未入场：订单保留，按预约开始→结束时间段计费并标记欠费
                ParkingOrder linkedOrder = orderMapper.selectOne(new LambdaQueryWrapper<ParkingOrder>()
                        .eq(ParkingOrder::getReservationId, r.getReservationId())
                        .last("limit 1"));
                if (linkedOrder != null && linkedOrder.getPayStatus() != 1) {
                    linkedOrder.setExitTime(r.getEndTime());
                    linkedOrder.setParkDuration((int) Duration.between(r.getStartTime(), r.getEndTime()).toMinutes());
                    linkedOrder.setTotalAmount(bizService.calcAmount(r.getStartTime(), r.getEndTime()));
                    linkedOrder.setPayStatus(2);
                    orderMapper.updateById(linkedOrder);
                }
            }
        }
        model.addAttribute("reservations", reservations);
        model.addAttribute("now", now);
        // 区域预测（当前空闲 / 未来2h预计空闲），同时用于"按区域预约"的可用车位数量展示
        model.addAttribute("areaStats", recommendService.areaStats(2));
        // 我的订单（嵌入预约页下方，方便查看与缴费）
        List<String> carNums = myCarNums(user.getUserId());
        List<ParkingOrder> orders = new ArrayList<>();
        if (!carNums.isEmpty()) {
            orders = orderMapper.selectList(new LambdaQueryWrapper<ParkingOrder>()
                    .in(ParkingOrder::getCarNum, carNums)
                    .orderByDesc(ParkingOrder::getEnterTime));
        }
        model.addAttribute("orders", orders);
        return "customer/reserve";
    }

    @Transactional
    @PostMapping("/reserve/add")
    public String reserveAdd(String carNum, String areaType,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
                             HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";

        // 校验车牌归属
        UserVehicle vehicle = vehicleMapper.selectOne(new LambdaQueryWrapper<UserVehicle>()
                .eq(UserVehicle::getUserId, user.getUserId())
                .eq(UserVehicle::getCarNum, carNum));
        if (vehicle == null) {
            return Msg.redirect("/customer/reserve", "只能预约本人名下车辆");
        }
        // 校验区域：在该区域内自动分配一个空闲车位（按距入口距离由近到远，优先最近）
        if (areaType == null || areaType.trim().isEmpty()) {
            return Msg.redirect("/customer/reserve", "请选择预约区域");
        }
        List<ParkingSpace> freeSpaces = spaceMapper.selectList(new LambdaQueryWrapper<ParkingSpace>()
                .eq(ParkingSpace::getAreaType, areaType.trim())
                .eq(ParkingSpace::getStatus, 0)
                .orderByAsc(ParkingSpace::getDistanceM));
        if (freeSpaces.isEmpty()) {
            return Msg.redirect("/customer/reserve", "该区域当前没有可用车位，请选择其他区域");
        }
        ParkingSpace space = freeSpaces.get(0);
        Integer spaceId = space.getSpaceId();
        // 校验时间段
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            return Msg.redirect("/customer/reserve", "预约时间段不合法");
        }
        if (startTime.isBefore(LocalDateTime.now())) {
            return Msg.redirect("/customer/reserve", "预约开始时间不能早于当前时间");
        }

        // 创建预约单
        SpaceReservation reservation = new SpaceReservation();
        reservation.setReservationNo(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        reservation.setUserId(user.getUserId());
        reservation.setCarNum(carNum);
        reservation.setSpaceId(spaceId);
        reservation.setStartTime(startTime);
        reservation.setEndTime(endTime);
        reservation.setStatus(0);
        reservationMapper.insert(reservation);

        // 锁定车位为“已预约”
        space.setStatus(3);
        space.setCarNum(carNum);
        spaceMapper.updateById(space);

        // 预约成功自动生成订单（按预约开始时间计费：订单入场时间 = 预约开始时间）
        ParkingOrder order = new ParkingOrder();
        order.setOrderNo(bizService.nextOrderNo());
        order.setCarNum(carNum);
        order.setEnterTime(startTime);
        order.setSpaceId(spaceId);
        order.setPayStatus(0);
        order.setReservationId(reservation.getReservationId());
        orderMapper.insert(order);

        return Msg.redirect("/customer/reserve", "预约成功，订单已生成，请在预约时间内到场入场");
    }

    @Transactional
    @GetMapping("/reserve/cancel/{id}")
    public String reserveCancel(@PathVariable Integer id, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";
        SpaceReservation reservation = reservationMapper.selectById(id);
        if (reservation != null
                && reservation.getUserId().equals(user.getUserId())
                && reservation.getStatus() == 0) {
            // 到达预约开始时间后无法取消订单（预约、订单均不可取消）
            if (!reservation.getStartTime().isAfter(LocalDateTime.now())) {
                return Msg.redirect("/customer/reserve", "已到预约开始时间，无法取消订单");
            }
            reservation.setStatus(2);
            reservationMapper.updateById(reservation);
            // 释放车位（同时清空绑定的车牌号）
            spaceMapper.update(null, new LambdaUpdateWrapper<ParkingSpace>()
                    .eq(ParkingSpace::getSpaceId, reservation.getSpaceId())
                    .set(ParkingSpace::getStatus, 0)
                    .set(ParkingSpace::getCarNum, null));
            // 取消预约同时删除自动生成的订单
            orderMapper.delete(new LambdaQueryWrapper<ParkingOrder>()
                    .eq(ParkingOrder::getReservationId, reservation.getReservationId()));
        }
        return "redirect:/customer/reserve";
    }

    // ==================== 订单缴费（订单列表已合并至预约页下方展示） ====================

    /** 客户自助缴费（仅限本人名下车辆订单） */
    @GetMapping("/order/pay/{id}")
    public String orderPay(@PathVariable Integer id, HttpSession session) {
        SysUser user = currentUser(session);
        if (user == null) return "redirect:/auth/login";
        ParkingOrder order = orderMapper.selectById(id);
        if (order == null) return "redirect:/customer/reserve";
        List<String> carNums = myCarNums(user.getUserId());
        if (!carNums.contains(order.getCarNum())) {
            return Msg.redirect("/customer/reserve", "无权操作该订单");
        }
        if (bizService.payOrder(id)) {
            return Msg.redirect("/customer/reserve", "支付成功");
        }
        return Msg.redirect("/customer/reserve", "订单已支付或不存在");
    }
}
