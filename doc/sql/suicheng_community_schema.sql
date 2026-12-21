-- MySQL dump 10.13  Distrib 8.0.45, for macos15 (x86_64)
--
-- Host: 127.0.0.1    Database: suicheng_community
-- ------------------------------------------------------
-- Server version	8.0.45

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
-- Current Database: `suicheng_community`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `suicheng_community` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `suicheng_community`;

--
-- Table structure for table `tb_house`
--

DROP TABLE IF EXISTS `tb_house`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tb_house` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `community_id` bigint NOT NULL DEFAULT '1' COMMENT '所属小区ID(预留多小区扩展)',
  `community_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '荷香东苑' COMMENT '小区名称',
  `building` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '楼栋(如 3栋)',
  `unit` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '1单元' COMMENT '单元(如 2单元)',
  `room_no` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '房号(如 501室)',
  `full_room` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '完整房屋名称(如 荷香东苑 3栋2单元501室)',
  `area` decimal(10,2) NOT NULL DEFAULT '100.00' COMMENT '建筑面积(㎡)',
  `house_type` tinyint NOT NULL DEFAULT '1' COMMENT '房屋类型: 1-业主 2-家属 3-租户 4-商铺',
  `owner_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '产权人姓名',
  `owner_phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '产权人手机号',
  `auth_status` tinyint NOT NULL DEFAULT '0' COMMENT '认证状态: 0-未认证 1-待审核 2-已认证 3-已驳回',
  `arrears_fen` bigint NOT NULL DEFAULT '0' COMMENT '当前欠费总额(分)',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-否 1-是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_community_building` (`community_id`,`building`),
  KEY `idx_full_room` (`full_room`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房屋台账表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tb_house_member`
--

DROP TABLE IF EXISTS `tb_house_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tb_house_member` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `community_id` bigint NOT NULL DEFAULT '1' COMMENT '所属小区ID(预留多小区扩展)',
  `house_id` bigint NOT NULL COMMENT '关联房屋ID',
  `user_id` bigint DEFAULT NULL COMMENT '关联小程序用户ID',
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '申请人/成员姓名',
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '联系电话',
  `relation` tinyint NOT NULL DEFAULT '1' COMMENT '与房屋关系: 1-本人 2-配偶 3-子女 4-租户 5-监护家属',
  `cert_info` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '佐证材料说明',
  `cert_urls` text COLLATE utf8mb4_unicode_ci COMMENT '材料图片地址(逗号分隔)',
  `is_main` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否设为主房屋: 0-否 1-是',
  `auth_status` tinyint NOT NULL DEFAULT '1' COMMENT '审核状态: 1-待审核 2-已通过 3-已驳回',
  `valid_until` date DEFAULT NULL COMMENT '租户认证有效期截止日',
  `reject_reason` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '驳回原因',
  `auth_perms` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '家属授权权限(如 order_pay,health_view,confirm_service,alert_notify)',
  `auditor_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '审核员姓名',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-否 1-是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_house_id` (`house_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_auth_status` (`community_id`,`auth_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房屋认证审核与成员授权表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tb_sys_role`
--

DROP TABLE IF EXISTS `tb_sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tb_sys_role` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `community_id` bigint NOT NULL DEFAULT '1' COMMENT '所属小区ID(预留多小区扩展)',
  `role_code` tinyint NOT NULL COMMENT '岗位角色枚举: 1-物业经理 2-社区运营 3-社区客服 4-财务结算 5-工程主管',
  `role_label` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '岗位名称',
  `perm_keys` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '权限标识集合(逗号分隔)',
  `marketing_rule` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '营销权限与阈值规则JSON',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_community_role` (`community_id`,`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PC端角色权限矩阵表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tb_sys_user`
--

DROP TABLE IF EXISTS `tb_sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tb_sys_user` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `community_id` bigint NOT NULL DEFAULT '1' COMMENT '所属小区ID(预留多小区扩展)',
  `username` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录账号',
  `password` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'BCrypt加密密码',
  `real_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '员工姓名',
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '手机号',
  `role_code` tinyint NOT NULL DEFAULT '3' COMMENT '岗位角色: 1-物业经理 2-社区运营 3-社区客服 4-财务结算 5-工程主管',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '账号状态: 1-启用 0-停用',
  `last_login_at` datetime DEFAULT NULL COMMENT '最近登录时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-否 1-是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PC端物业员工账号表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tb_user`
--

DROP TABLE IF EXISTS `tb_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tb_user` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `community_id` bigint NOT NULL DEFAULT '1' COMMENT '所属小区ID(预留多小区扩展)',
  `community_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '荷香东苑' COMMENT '所属小区名称',
  `openid` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '微信小程序openid',
  `nickname` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '绥城居民' COMMENT '昵称',
  `avatar_url` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '头像地址',
  `real_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '实名姓名(注册后补全)',
  `id_card` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '身份证号(注册后补全)',
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '联系电话(注册后补全)',
  `address` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '默认联系/收货地址(注册后补全)',
  `agreed_terms` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否同意用户协议与隐私条款: 0-否 1-是',
  `agreed_terms_at` datetime DEFAULT NULL COMMENT '同意条款时间',
  `role` tinyint NOT NULL DEFAULT '0' COMMENT '小程序角色: 0-未认证 1-业主 2-商家 3-物业',
  `verified` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否完成身份/房屋认证: 0-未认证 1-已认证',
  `current_house_id` bigint DEFAULT NULL COMMENT '当前主房屋ID',
  `points` int NOT NULL DEFAULT '0' COMMENT '社区积分',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '账号状态: 1-正常 0-禁用',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-否 1-是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_openid` (`openid`),
  KEY `idx_community_role` (`community_id`,`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小程序统一用户表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping events for database 'suicheng_community'
--

--
-- Dumping routines for database 'suicheng_community'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-18 19:37:28
