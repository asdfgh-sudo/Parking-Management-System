-- ============================================================
-- 02-customer.sql  客户角色 & 客户业务表增量脚本
-- 说明：在 01-parking_system.sql 基础上增量执行，可重复执行（幂等）
--   1. sys_role 增加“客户”角色（role_id=3, role_code=customer）
--   2. sys_user 增加测试客户账号 user01 / 123456
--   3. 新建 user_vehicle 客户车辆表（绑定车牌）
--   4. 新建 space_reservation 车位预约表
-- ============================================================

-- ---------- 1. 客户角色 ----------
INSERT INTO `sys_role` (`role_id`, `role_name`, `role_code`)
VALUES (3, '客户', 'customer')
ON DUPLICATE KEY UPDATE `role_name` = '客户', `role_code` = 'customer';

-- ---------- 2. 测试客户账号（user01 / 123456） ----------
INSERT INTO `sys_user` (`user_id`, `username`, `password`, `real_name`, `role_id`, `status`, `create_time`)
VALUES (3, 'user01', '123456', '客户小王', 3, 1, NOW())
ON DUPLICATE KEY UPDATE `real_name` = '客户小王', `role_id` = 3, `status` = 1;

-- ---------- 3. 客户车辆表 ----------
CREATE TABLE IF NOT EXISTS `user_vehicle` (
  `vehicle_id` int NOT NULL AUTO_INCREMENT,
  `user_id` int NOT NULL COMMENT '所属客户用户ID',
  `car_num` varchar(20) NOT NULL COMMENT '车牌号',
  `car_type` tinyint DEFAULT '1' COMMENT '1临时车 2月租车 3免费车',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`vehicle_id`),
  UNIQUE KEY `uk_user_car` (`user_id`, `car_num`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户车辆信息表';

-- 示例数据：为客户小王预置一辆车
INSERT INTO `user_vehicle` (`user_id`, `car_num`, `car_type`, `create_time`)
SELECT 3, '蒙B88888', 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `user_vehicle` WHERE `user_id` = 3 AND `car_num` = '蒙B88888');

-- ---------- 4. 车位预约表 ----------
CREATE TABLE IF NOT EXISTS `space_reservation` (
  `reservation_id` int NOT NULL AUTO_INCREMENT,
  `reservation_no` varchar(30) NOT NULL COMMENT '预约单号',
  `user_id` int NOT NULL COMMENT '预约客户用户ID',
  `car_num` varchar(20) NOT NULL COMMENT '预约车牌号',
  `space_id` int NOT NULL COMMENT '预约车位ID',
  `start_time` datetime NOT NULL COMMENT '预约开始时间',
  `end_time` datetime NOT NULL COMMENT '预约结束时间',
  `status` tinyint DEFAULT '0' COMMENT '0待入场 1已入场 2已取消 3已过期',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`reservation_id`),
  UNIQUE KEY `reservation_no` (`reservation_no`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='车位预约表';
