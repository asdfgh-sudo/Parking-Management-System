# 停车场管理系统 Parking Management System

基于 Spring Boot 3.1.6 + MyBatis-Plus 3.5.5 + Thymeleaf + MySQL 8 的停车场管理系统，包含管理员后台与客户自助端两部分。

## 功能概览

- 用户与权限：登录、注册、角色分流（超级管理员 / 收费员 / 客户），自定义登录拦截器
- 前台框架：Thymeleaf 公共布局、Bootstrap 5 / Bootstrap Icons 静态资源、系统首页
- 车位管理：车位增删改查与列表、客户车位预约、空闲率预测与智能车位推荐
- 车辆出入记录：停车记录录入与查询、客户车辆绑定
- 订单计费：计费规则维护、停车订单结算
- 黑名单与统计：黑名单管理、运营统计、车位排班统计

## 技术栈

Spring Boot 3.1.6 / Java 17 / MyBatis-Plus 3.5.5 / Thymeleaf / Bootstrap 5 / MySQL 8.0 / Docker Compose

## 目录结构

```
src/main/java/com/parking
├── config       登录拦截器、Web 与 MyBatis-Plus 配置
├── controller   管理员端与客户端的各个 Controller
├── entity       实体类
├── mapper       MyBatis-Plus Mapper 接口
├── service      订单结算、车位推荐等业务服务
└── util         通用工具
src/main/resources
├── templates    Thymeleaf 页面（common / user / auth / space / car / order / stat / customer）
├── static       css、js、fonts 静态资源
└── application.yml
mysql-init       数据库初始化脚本
```

## 协作分工

| 成员 | 分支 | 负责模块 |
| --- | --- | --- |
| asdfgh-sudo | feature/user-auth | 工程骨架、用户认证与权限、部署脚本 |
| ZTHRM818 | feature/frontend-base | 前台基础框架、用户与权限页面、客户门户首页 |
| novemBart | feature/parking-space | 车位管理、车位预约、智能车位推荐 |
| HSL123-OPS | feature/car-record | 车辆出入记录、客户车辆 |
| aminnn-art | feature/order-billing | 订单与计费规则 |
| xxuanzhi2-oss | feature/blacklist-stat | 黑名单管理与统计报表 |


