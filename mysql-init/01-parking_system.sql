-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: parking_system
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `charging_rule`
--

DROP TABLE IF EXISTS `charging_rule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `charging_rule` (
  `rule_id` int NOT NULL AUTO_INCREMENT,
  `first_hour_price` decimal(10,2) DEFAULT '5.00' COMMENT '首小时费用',
  `per_hour_price` decimal(10,2) DEFAULT '2.00' COMMENT '续时单价',
  `day_max_price` decimal(10,2) DEFAULT '20.00' COMMENT '单日封顶',
  `month_price` decimal(10,2) DEFAULT '300.00' COMMENT '月租价格',
  PRIMARY KEY (`rule_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `charging_rule`
--

LOCK TABLES `charging_rule` WRITE;
/*!40000 ALTER TABLE `charging_rule` DISABLE KEYS */;
INSERT INTO `charging_rule` VALUES (1,5.00,2.00,20.00,300.00);
/*!40000 ALTER TABLE `charging_rule` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `parking_blacklist`
--

DROP TABLE IF EXISTS `parking_blacklist`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_blacklist` (
  `black_id` int NOT NULL AUTO_INCREMENT,
  `car_num` varchar(20) NOT NULL,
  `reason` varchar(100) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`black_id`),
  UNIQUE KEY `car_num` (`car_num`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `parking_blacklist`
--

LOCK TABLES `parking_blacklist` WRITE;
/*!40000 ALTER TABLE `parking_blacklist` DISABLE KEYS */;
/*!40000 ALTER TABLE `parking_blacklist` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `parking_car_record`
--

DROP TABLE IF EXISTS `parking_car_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_car_record` (
  `record_id` int NOT NULL AUTO_INCREMENT,
  `car_num` varchar(20) NOT NULL,
  `car_type` tinyint DEFAULT '1' COMMENT '1临时车 2月租车 3免费车',
  `enter_time` datetime NOT NULL,
  `exit_time` datetime DEFAULT NULL,
  `space_id` int DEFAULT NULL,
  `operator` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`record_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `parking_car_record`
--

LOCK TABLES `parking_car_record` WRITE;
/*!40000 ALTER TABLE `parking_car_record` DISABLE KEYS */;
INSERT INTO `parking_car_record` VALUES (1,'蒙A111111',1,'2026-10-20 10:31:21','2026-10-20 10:31:41',1,'收费员张三');
/*!40000 ALTER TABLE `parking_car_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `parking_order`
--

DROP TABLE IF EXISTS `parking_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_order` (
  `order_id` int NOT NULL AUTO_INCREMENT,
  `order_no` varchar(30) NOT NULL,
  `car_num` varchar(20) NOT NULL,
  `enter_time` datetime NOT NULL,
  `exit_time` datetime DEFAULT NULL,
  `park_duration` int DEFAULT NULL COMMENT '停车时长(分钟)',
  `total_amount` decimal(10,2) DEFAULT '0.00',
  `pay_status` tinyint DEFAULT '0' COMMENT '0未支付 1已支付 2欠费',
  `pay_time` datetime DEFAULT NULL,
  `space_id` int DEFAULT NULL,
  `reservation_id` int DEFAULT NULL COMMENT '关联预约ID（预约成功自动生成订单时写入）',
  PRIMARY KEY (`order_id`),
  UNIQUE KEY `order_no` (`order_no`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `parking_order`
--

LOCK TABLES `parking_order` WRITE;
/*!40000 ALTER TABLE `parking_order` DISABLE KEYS */;
INSERT INTO `parking_order` VALUES (1,'71d0abb663b748459a36','蒙A111111','2026-10-20 10:31:21','2026-10-20 10:31:41',0,5.00,1,'2026-10-20 10:31:41',1,NULL);
/*!40000 ALTER TABLE `parking_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `parking_space`
--

DROP TABLE IF EXISTS `parking_space`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_space` (
  `space_id` int NOT NULL AUTO_INCREMENT,
  `space_code` varchar(20) NOT NULL COMMENT '车位编号',
  `area_type` varchar(20) DEFAULT '临时区' COMMENT '临时区/月租区',
  `status` tinyint DEFAULT '0' COMMENT '0空闲 1占用 2故障',
  `car_num` varchar(20) DEFAULT NULL COMMENT '绑定车牌号',
  `distance_m` int NOT NULL DEFAULT '0' COMMENT '距入口距离(米)',
  PRIMARY KEY (`space_id`),
  UNIQUE KEY `space_code` (`space_code`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `parking_space`
--

LOCK TABLES `parking_space` WRITE;
/*!40000 ALTER TABLE `parking_space` DISABLE KEYS */;
INSERT INTO `parking_space` VALUES (1,'A001','临时区',0,'蒙A111111',60),(2,'A002','临时区',0,NULL,80),(3,'A003','临时区',0,NULL,100),(4,'A004','临时区',0,NULL,120),(5,'A005','临时区',0,NULL,140),(6,'B001','月租区',0,NULL,160),(7,'B002','月租区',0,NULL,180),(8,'B003','月租区',0,NULL,200),(9,'B004','月租区',0,NULL,220),(10,'B005','月租区',0,NULL,240);
/*!40000 ALTER TABLE `parking_space` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role`
--

DROP TABLE IF EXISTS `sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role` (
  `role_id` int NOT NULL AUTO_INCREMENT,
  `role_name` varchar(20) NOT NULL COMMENT '角色名：管理员/收费员',
  `role_code` varchar(20) NOT NULL,
  PRIMARY KEY (`role_id`),
  UNIQUE KEY `role_code` (`role_code`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` VALUES (1,'超级管理员','admin'),(2,'收费员','operator');
/*!40000 ALTER TABLE `sys_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user`
--

DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `user_id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(30) NOT NULL,
  `password` varchar(100) NOT NULL,
  `real_name` varchar(20) DEFAULT NULL,
  `role_id` int NOT NULL,
  `status` tinyint DEFAULT '1' COMMENT '1正常 0禁用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `username` (`username`),
  KEY `role_id` (`role_id`),
  CONSTRAINT `sys_user_ibfk_1` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user`
--

LOCK TABLES `sys_user` WRITE;
/*!40000 ALTER TABLE `sys_user` DISABLE KEYS */;
INSERT INTO `sys_user` VALUES (1,'admin','123456','管理员',1,1,'2026-10-10 09:30:49'),(2,'op01','123456','收费员张三',2,1,'2026-10-10 09:30:49');
/*!40000 ALTER TABLE `sys_user` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-10-20 16:39:53
