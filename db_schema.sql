
/*
 * 匠心坊 (Craftsman Workshop) - Database Schema
 * Version: 1.0.0
 * Database: MySQL 8.0+
 * Charset: utf8mb4
 */

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =================================================================
-- 1. 用户模块 (User Module)
-- =================================================================

-- 系统用户表 (Base User)
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(64) NOT NULL COMMENT '用户名',
  `password` varchar(128) NOT NULL COMMENT '加密密码 (BCrypt)',
  `nickname` varchar(64) DEFAULT NULL COMMENT '昵称',
  `mobile` varchar(20) DEFAULT NULL COMMENT '手机号',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像URL',
  `role` tinyint NOT NULL DEFAULT '1' COMMENT '角色: 0-管理员, 1-消费者, 2-手工艺人',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态: 0-禁用, 1-启用',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_mobile` (`mobile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户表';

-- 匠人档案表 (Artisan Profile - Extension of sys_user)
DROP TABLE IF EXISTS `artisan_profile`;
CREATE TABLE `artisan_profile` (
  `user_id` bigint NOT NULL COMMENT '关联sys_user.id',
  `real_name` varchar(64) NOT NULL COMMENT '真实姓名',
  `id_card_mask` varchar(20) DEFAULT NULL COMMENT '身份证号(脱敏)',
  `title` varchar(64) DEFAULT NULL COMMENT '头衔(如: 非遗传承人)',
  `skills` json DEFAULT NULL COMMENT '擅长领域标签 JSON ["陶瓷", "木工"]',
  `years_of_exp` int DEFAULT '0' COMMENT '从业年限',
  `portfolio_url` varchar(255) DEFAULT NULL COMMENT '作品集外部链接',
  `bio` varchar(500) DEFAULT NULL COMMENT '个人简介',
  `verify_status` tinyint DEFAULT '0' COMMENT '审核状态: 0-待审核, 1-通过, 2-驳回',
  `verify_time` datetime DEFAULT NULL COMMENT '审核时间',
  PRIMARY KEY (`user_id`),
  KEY `idx_verify_status` (`verify_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手工艺人档案表';


-- =================================================================
-- 2. 商品模块 (Product Module)
-- =================================================================

-- 商品分类表 (Category - Tree Structure)
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT '0' COMMENT '父分类ID (0为根节点)',
  `name` varchar(64) NOT NULL COMMENT '分类名称',
  `level` int DEFAULT '1' COMMENT '层级',
  `sort_order` int DEFAULT '0' COMMENT '排序权重',
  `icon_url` varchar(255) DEFAULT NULL COMMENT '图标URL',
  `is_deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类表';

-- 商品主表 (Product)
DROP TABLE IF EXISTS `product`;
CREATE TABLE `product` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `artisan_id` bigint NOT NULL COMMENT '所属匠人ID',
  `category_id` bigint NOT NULL COMMENT '分类ID',
  `name` varchar(128) NOT NULL COMMENT '商品名称',
  `sub_title` varchar(255) DEFAULT NULL COMMENT '副标题/卖点',
  `type` tinyint NOT NULL DEFAULT '1' COMMENT '类型: 1-成品(Fixed), 2-支持定制(Customizable)',
  `main_images` json DEFAULT NULL COMMENT '主图轮播 JSON ["url1", "url2"]',
  `detail_html` text COMMENT '详情页HTML',
  `price_min` decimal(10,2) DEFAULT '0.00' COMMENT '展示最低价',
  `status` tinyint DEFAULT '1' COMMENT '状态: 0-下架, 1-上架, 2-审核中',
  `sales_count` int DEFAULT '0' COMMENT '销量',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品表';

-- 商品规格SKU表 (Product SKU)
DROP TABLE IF EXISTS `product_sku`;
CREATE TABLE `product_sku` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL COMMENT '关联商品ID',
  `specs` json NOT NULL COMMENT '规格键值对 JSON {"color": "红", "size": "L"}',
  `price` decimal(10,2) NOT NULL COMMENT '价格',
  `stock` int NOT NULL DEFAULT '0' COMMENT '库存',
  `sku_code` varchar(64) DEFAULT NULL COMMENT '商家编码',
  PRIMARY KEY (`id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品规格表';


-- =================================================================
-- 3. 定制核心模块 (Customization Core)
-- =================================================================

-- 定制需求表 (Custom Requirement - C2B Entry)
DROP TABLE IF EXISTS `custom_requirement`;
CREATE TABLE `custom_requirement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '发起需求的消费者ID',
  `title` varchar(128) DEFAULT NULL COMMENT '需求标题简述',
  `description` text NOT NULL COMMENT '详细需求描述',
  `category_id` bigint DEFAULT NULL COMMENT '期望分类',
  `budget_min` decimal(10,2) DEFAULT NULL COMMENT '预算下限',
  `budget_max` decimal(10,2) DEFAULT NULL COMMENT '预算上限',
  `expected_deadline` date DEFAULT NULL COMMENT '期望交付日期',
  `ref_images` json DEFAULT NULL COMMENT '参考图 JSON ["url1", "url2"]',
  `status` varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '状态: INIT, COMMUNICATING, LOCKED, COMPLETED, CANCELLED',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制需求表';

-- 定制设计方案表 (Custom Design/Proposal)
DROP TABLE IF EXISTS `custom_design`;
CREATE TABLE `custom_design` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `requirement_id` bigint NOT NULL COMMENT '关联的需求ID',
  `artisan_id` bigint NOT NULL COMMENT '提供方案的匠人ID',
  `title` varchar(128) NOT NULL COMMENT '方案标题',
  `description` text COMMENT '方案详细说明(包含工艺、材质)',
  `design_images` json DEFAULT NULL COMMENT '设计图/草图 JSON',
  `quote_price` decimal(10,2) NOT NULL COMMENT '最终报价',
  `construction_days` int NOT NULL COMMENT '制作工期(天)',
  `version` int DEFAULT '1' COMMENT '版本号(用于修改记录)',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '状态: DRAFT(草稿), PENDING(待确认), ACCEPTED(已采纳), REJECTED(已拒绝)',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_req_artisan` (`requirement_id`, `artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制设计方案表';

-- 定制订单流转日志 (State Machine Log)
DROP TABLE IF EXISTS `custom_order_flow`;
CREATE TABLE `custom_order_flow` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `requirement_id` bigint NOT NULL COMMENT '需求ID',
  `design_id` bigint DEFAULT NULL COMMENT '关联的方案ID(如果有)',
  `prev_status` varchar(32) DEFAULT NULL COMMENT '变更前状态',
  `curr_status` varchar(32) NOT NULL COMMENT '变更后状态',
  `operator_id` bigint NOT NULL COMMENT '操作人ID',
  `remark` varchar(255) DEFAULT NULL COMMENT '操作备注(如: 支付首款，确认图纸)',
  `action_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  PRIMARY KEY (`id`),
  KEY `idx_req_id` (`requirement_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制流程流转日志';



-- ????????? (Custom Order)
DROP TABLE IF EXISTS `custom_order`;
CREATE TABLE `custom_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '???ID',
  `requirement_id` bigint NOT NULL COMMENT '????D',
  `proposal_id` bigint DEFAULT NULL COMMENT '???ID',
  `buyer_id` bigint NOT NULL COMMENT '???ID',
  `artisan_id` bigint NOT NULL COMMENT '???ID',
  `stage` varchar(32) NOT NULL DEFAULT 'COMMUNICATING' COMMENT '??????: COMMUNICATING/PRODUCING/SHIPPED/COMPLETED',
  `sub_status` varchar(64) DEFAULT NULL COMMENT '?????(?? ?????/??)',
  `confirmation_doc_url` varchar(512) DEFAULT NULL COMMENT '??????????? / ????',
  `confirmation_notes` text COMMENT '??????/???',
  `confirm_buyer_signed` tinyint NOT NULL DEFAULT '0' COMMENT '??????',
  `confirm_artisan_signed` tinyint NOT NULL DEFAULT '0' COMMENT '??????',
  `confirmed_at` datetime DEFAULT NULL COMMENT '??????',
  `qc_required` tinyint NOT NULL DEFAULT '0' COMMENT '?????QC',
  `qc_passed` tinyint NOT NULL DEFAULT '0' COMMENT 'QC??????',
  `producing_started_at` datetime DEFAULT NULL COMMENT '??????????',
  `shipped_at` datetime DEFAULT NULL COMMENT '??????',
  `delivered_at` datetime DEFAULT NULL COMMENT '??????',
  `completed_at` datetime DEFAULT NULL COMMENT '??????',
  `after_sale_until` datetime DEFAULT NULL COMMENT '???????????',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_req_id` (`requirement_id`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_buyer_id` (`buyer_id`),
  KEY `idx_stage` (`stage`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='?????????';

-- ???????? (Communication Log)
DROP TABLE IF EXISTS `custom_communication_log`;
CREATE TABLE `custom_communication_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '??????ID',
  `requirement_id` bigint DEFAULT NULL COMMENT '????D',
  `sender_id` bigint NOT NULL COMMENT '?????????D',
  `sender_role` varchar(16) DEFAULT NULL COMMENT 'sender role: buyer/artisan/admin/system',
  `type` varchar(16) NOT NULL DEFAULT 'text' COMMENT 'text/image/voice/system/confirm',
  `content` text COMMENT '??????',
  `attachment_urls` json DEFAULT NULL COMMENT '???URL JSON',
  `confirmation_points` json DEFAULT NULL COMMENT '?????? JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_req_id` (`requirement_id`),
  KEY `idx_sender_id` (`sender_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='???????????';

-- ???/?????? (Production Log)
DROP TABLE IF EXISTS `custom_production_log`;
CREATE TABLE `custom_production_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '??????ID',
  `artisan_id` bigint NOT NULL COMMENT '???ID',
  `node` varchar(64) NOT NULL COMMENT '??????',
  `detail` text COMMENT '??????/??',
  `hours_spent` decimal(6,2) DEFAULT '0.00' COMMENT '???(???)',
  `material_batch` varchar(64) DEFAULT NULL COMMENT '??????',
  `media_urls` json DEFAULT NULL COMMENT '???/??? JSON',
  `qc_flag` tinyint NOT NULL DEFAULT '0' COMMENT '???QC???',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='??????????';

-- ??? (Logistics)
DROP TABLE IF EXISTS `custom_logistics`;
CREATE TABLE `custom_logistics` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '??????ID',
  `company` varchar(64) DEFAULT NULL COMMENT 'Logistics company',
  `tracking_no` varchar(64) DEFAULT NULL COMMENT '?????',
  `latest_status` varchar(128) DEFAULT NULL COMMENT '???????',
  `latest_time` datetime DEFAULT NULL COMMENT '??????????',
  `raw_trace` json DEFAULT NULL COMMENT '?????? JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_tracking_no` (`tracking_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='??????';

ALTER TABLE `order_info`
  ADD COLUMN IF NOT EXISTS `shipped_at` datetime DEFAULT NULL COMMENT '订单发货时间',
  ADD COLUMN IF NOT EXISTS `completed_at` datetime DEFAULT NULL COMMENT '订单完成时间',
  ADD COLUMN IF NOT EXISTS `refunded_at` datetime DEFAULT NULL COMMENT '订单退款时间',
  ADD COLUMN IF NOT EXISTS `review_rating` int DEFAULT NULL COMMENT '订单评分',
  ADD COLUMN IF NOT EXISTS `review_content` varchar(1000) DEFAULT NULL COMMENT '订单评价内容',
  ADD COLUMN IF NOT EXISTS `reviewed_at` datetime DEFAULT NULL COMMENT '订单评价时间';

-- =================================================================
-- 4. 社区模块 (Community Module)
-- =================================================================

-- 社区动态/帖子表 (Community Post)
DROP TABLE IF EXISTS `community_post`;
CREATE TABLE `community_post` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '发布者ID',
  `content` varchar(2000) DEFAULT NULL COMMENT '文字内容',
  `media_type` tinyint DEFAULT '1' COMMENT '1-图片, 2-视频',
  `media_urls` json DEFAULT NULL COMMENT '资源地址 JSON (九宫格)',
  `related_product_id` bigint DEFAULT NULL COMMENT '关联商品ID(带货)',
  `like_count` int DEFAULT '0' COMMENT '点赞数',
  `view_count` int DEFAULT '0' COMMENT '浏览数',
  `status` tinyint DEFAULT '1' COMMENT '1-正常, 0-屏蔽',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区动态表';

-- 帖子评论表 (Post Comment)
DROP TABLE IF EXISTS `post_comment`;
CREATE TABLE `post_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `post_id` bigint NOT NULL COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '评论人ID',
  `parent_id` bigint DEFAULT '0' COMMENT '父评论ID(0为一级评论)',
  `reply_to_uid` bigint DEFAULT NULL COMMENT '被回复人ID',
  `content` varchar(500) NOT NULL COMMENT '评论内容',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `is_deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_post_id` (`post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区评论表';

SET FOREIGN_KEY_CHECKS = 1;
