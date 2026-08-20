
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
  `verify_status` tinyint NOT NULL DEFAULT '1' COMMENT '审核状态: 0-待审核, 1-已通过, 2-已拒绝(匠人专属)',
  `skills` varchar(255) DEFAULT NULL COMMENT '擅长领域(匠人专属)',
  `portfolio` varchar(500) DEFAULT NULL COMMENT '作品集链接(匠人专属)',
  `bio` varchar(1000) DEFAULT NULL COMMENT '个人简介(匠人专属)',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_mobile` (`mobile`),
  KEY `idx_role` (`role`),
  KEY `idx_verify_status` (`verify_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户表';
-- 注: artisan_profile 表为匠人扩展信息预留(JPA 实体 User 将 verify_status/skills/portfolio/bio 内联于 sys_user)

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
  `status` varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '状态: INIT, COMMUNICATING, LOCKED, PRODUCING, SHIPPED, COMPLETED, CANCELLED',
  `visitor_info` varchar(255) DEFAULT NULL COMMENT '访客信息(匿名咨询时)',
  `assigned_artisan_id` bigint DEFAULT NULL COMMENT '指派的匠人ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`),
  KEY `idx_assigned_artisan_id` (`assigned_artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制需求表';

-- 设计方案表 (Design Proposal - 匠人针对定制需求提交的方案)
DROP TABLE IF EXISTS `design_proposal`;
CREATE TABLE `design_proposal` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `requirement_id` bigint NOT NULL COMMENT '关联的定制需求ID',
  `artisan_id` bigint NOT NULL COMMENT '匠人ID',
  `title` varchar(128) NOT NULL COMMENT '方案标题',
  `description` text COMMENT '方案描述(工艺、材质等)',
  `price` decimal(10,2) NOT NULL COMMENT '报价',
  `estimated_days` int DEFAULT NULL COMMENT '预估工期(天)',
  `design_images` json DEFAULT NULL COMMENT '设计稿图片 JSON ["url1","url2"]',
  `status` varchar(16) NOT NULL DEFAULT 'pending' COMMENT '状态: pending-待确认, accepted-已接受, rejected-已拒绝',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_requirement_id` (`requirement_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设计方案表';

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



-- 定制订单表 (Custom Order)
DROP TABLE IF EXISTS `custom_order`;
CREATE TABLE `custom_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `requirement_id` bigint NOT NULL COMMENT '关联需求ID',
  `proposal_id` bigint DEFAULT NULL COMMENT '关联方案ID',
  `buyer_id` bigint NOT NULL COMMENT '买家ID',
  `artisan_id` bigint NOT NULL COMMENT '匠人ID',
  `stage` varchar(32) NOT NULL DEFAULT 'COMMUNICATING' COMMENT '订单阶段: COMMUNICATING/PRODUCING/SHIPPED/COMPLETED',
  `sub_status` varchar(64) DEFAULT NULL COMMENT '子状态(如 待确认图纸/制作中)',
  `confirmation_doc_url` varchar(512) DEFAULT NULL COMMENT '确认文档URL / 最终图纸',
  `confirmation_notes` text COMMENT '确认备注/说明',
  `confirm_buyer_signed` tinyint NOT NULL DEFAULT '0' COMMENT '买家是否已签',
  `confirm_artisan_signed` tinyint NOT NULL DEFAULT '0' COMMENT '匠人是否已签',
  `confirmed_at` datetime DEFAULT NULL COMMENT '确认时间',
  `qc_required` tinyint NOT NULL DEFAULT '0' COMMENT '是否需要QC',
  `qc_passed` tinyint NOT NULL DEFAULT '0' COMMENT 'QC是否通过',
  `producing_started_at` datetime DEFAULT NULL COMMENT '制作开始时间',
  `shipped_at` datetime DEFAULT NULL COMMENT '发货时间',
  `delivered_at` datetime DEFAULT NULL COMMENT '交付时间',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `after_sale_until` datetime DEFAULT NULL COMMENT '售后截止时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_req_id` (`requirement_id`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_buyer_id` (`buyer_id`),
  KEY `idx_stage` (`stage`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制订单表';

-- 定制沟通日志表 (Communication Log)
DROP TABLE IF EXISTS `custom_communication_log`;
CREATE TABLE `custom_communication_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '关联订单ID',
  `requirement_id` bigint DEFAULT NULL COMMENT '需求ID',
  `sender_id` bigint NOT NULL COMMENT '发送者用户ID',
  `sender_role` varchar(16) DEFAULT NULL COMMENT 'sender role: buyer/artisan/admin/system',
  `type` varchar(16) NOT NULL DEFAULT 'text' COMMENT 'text/image/voice/system/confirm',
  `content` text COMMENT '消息内容',
  `attachment_urls` json DEFAULT NULL COMMENT '附件URL JSON',
  `confirmation_points` json DEFAULT NULL COMMENT '确认要点 JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_req_id` (`requirement_id`),
  KEY `idx_sender_id` (`sender_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定制沟通日志表';

-- 生产日志表 (Production Log)
DROP TABLE IF EXISTS `custom_production_log`;
CREATE TABLE `custom_production_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '关联订单ID',
  `artisan_id` bigint NOT NULL COMMENT '匠人ID',
  `node` varchar(64) NOT NULL COMMENT '生产节点名称',
  `detail` text COMMENT '节点详情/备注',
  `hours_spent` decimal(6,2) DEFAULT '0.00' COMMENT '工时(小时数)',
  `material_batch` varchar(64) DEFAULT NULL COMMENT '物料批次号',
  `media_urls` json DEFAULT NULL COMMENT '图片/视频 JSON',
  `qc_flag` tinyint NOT NULL DEFAULT '0' COMMENT '是否为QC检查点',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='生产日志表';

-- 物流表 (Logistics)
DROP TABLE IF EXISTS `custom_logistics`;
CREATE TABLE `custom_logistics` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '关联订单ID',
  `company` varchar(64) DEFAULT NULL COMMENT '物流公司',
  `tracking_no` varchar(64) DEFAULT NULL COMMENT '物流单号',
  `latest_status` varchar(128) DEFAULT NULL COMMENT '最新物流状态',
  `latest_time` datetime DEFAULT NULL COMMENT '最新状态更新时间',
  `raw_trace` json DEFAULT NULL COMMENT '原始轨迹 JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_tracking_no` (`tracking_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物流表';

-- 聊天会话表 (Conversation - 买家与匠人的全局会话,需求可选)
DROP TABLE IF EXISTS `conversation`;
CREATE TABLE `conversation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `consumer_id` bigint NOT NULL COMMENT '买家用户ID',
  `artisan_id` bigint NOT NULL COMMENT '匠人用户ID',
  `requirement_id` bigint DEFAULT NULL COMMENT '关联定制需求(可空,售前/售后咨询无)',
  `last_message_id` bigint DEFAULT NULL COMMENT '最后一条消息ID(冗余,加速列表)',
  `last_message_preview` varchar(200) DEFAULT NULL COMMENT '最后消息预览',
  `last_message_at` datetime DEFAULT NULL COMMENT '最后消息时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pair_req` (`consumer_id`,`artisan_id`,`requirement_id`),
  KEY `idx_artisan` (`artisan_id`),
  KEY `idx_consumer` (`consumer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天会话表';

-- 聊天消息表 (Chat Message - 用于定制需求在线沟通)
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` bigint DEFAULT NULL COMMENT '关联会话ID(新消息必填,旧消息为NULL)',
  `requirement_id` bigint NOT NULL COMMENT '关联的定制需求ID(兼容旧数据,新消息可填0)',
  `sender_id` bigint NOT NULL COMMENT '发送者用户ID',
  `artisan_id` bigint DEFAULT NULL COMMENT '相关的匠人ID(对话独立隔离维度)',
  `type` varchar(16) NOT NULL DEFAULT 'text' COMMENT '消息类型: text-文本, image-图片, proposal-方案通知',
  `content` text COMMENT '消息内容(文本消息)',
  `image_url` varchar(512) DEFAULT NULL COMMENT '图片URL(图片消息)',
  `is_read` tinyint NOT NULL DEFAULT '0' COMMENT '消息是否已被阅读',
  `proposal_id` bigint DEFAULT NULL COMMENT '关联的方案ID(方案通知消息)',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_conversation_id` (`conversation_id`),
  KEY `idx_requirement_id` (`requirement_id`),
  KEY `idx_sender_id` (`sender_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天消息表';


-- =================================================================
-- 3.1 电商交易模块 (E-Commerce Transaction Module)
-- =================================================================

-- 购物车表 (Cart Item)
DROP TABLE IF EXISTS `cart_item`;
CREATE TABLE `cart_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `sku_id` bigint DEFAULT NULL COMMENT '商品规格ID',
  `quantity` int NOT NULL DEFAULT '1' COMMENT '数量',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='购物车表';

-- 订单主表 (Order Info)
DROP TABLE IF EXISTS `order_info`;
CREATE TABLE `order_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` varchar(64) NOT NULL COMMENT '订单编号',
  `user_id` bigint NOT NULL COMMENT '下单用户ID',
  `total_amount` decimal(10,2) NOT NULL COMMENT '订单总金额',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING_PAYMENT' COMMENT '订单状态: PENDING_PAYMENT/PAID/SHIPPED/COMPLETED/REFUNDED',
  `logistics_company` varchar(64) DEFAULT NULL COMMENT '物流公司',
  `tracking_no` varchar(64) DEFAULT NULL COMMENT '物流单号',
  `payment_method` varchar(32) DEFAULT NULL COMMENT '支付方式',
  `payment_time` datetime DEFAULT NULL COMMENT '支付时间',
  `shipped_at` datetime DEFAULT NULL COMMENT '订单发货时间',
  `completed_at` datetime DEFAULT NULL COMMENT '订单完成时间',
  `refunded_at` datetime DEFAULT NULL COMMENT '订单退款时间',
  `review_rating` int DEFAULT NULL COMMENT '订单评分',
  `review_content` varchar(1000) DEFAULT NULL COMMENT '订单评价内容',
  `reviewed_at` datetime DEFAULT NULL COMMENT '订单评价时间',
  `receiver_name` varchar(50) NOT NULL COMMENT '收货人姓名',
  `receiver_phone` varchar(20) NOT NULL COMMENT '收货人电话',
  `shipping_address` varchar(255) NOT NULL COMMENT '收货地址',
  `remark` varchar(500) DEFAULT NULL COMMENT '订单备注',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单主表';

-- 订单商品明细表 (Order Item)
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_name` varchar(128) NOT NULL COMMENT '商品名称',
  `product_image` varchar(255) DEFAULT NULL COMMENT '商品图片',
  `price` decimal(10,2) NOT NULL COMMENT '价格',
  `quantity` int NOT NULL COMMENT '数量',
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单商品明细表';

-- =================================================================
-- 4. 社区模块 (Community Module)
-- =================================================================

-- 社区动态/帖子表 (Community Post)
DROP TABLE IF EXISTS `community_post`;
CREATE TABLE `community_post` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `artisan_id` bigint NOT NULL COMMENT '发布匠人ID',
  `type` varchar(32) NOT NULL COMMENT '动态类型',
  `title` varchar(128) DEFAULT NULL COMMENT '标题',
  `content` varchar(4000) NOT NULL COMMENT '文字内容',
  `images_json` varchar(4000) DEFAULT NULL COMMENT '图片地址 JSON',
  `tags_json` varchar(2000) DEFAULT NULL COMMENT '标签 JSON',
  `price` decimal(10,2) DEFAULT NULL COMMENT '关联价格(带货)',
  `likes_count` int NOT NULL DEFAULT '0' COMMENT '点赞数',
  `comments_count` int NOT NULL DEFAULT '0' COMMENT '评论数',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_is_deleted` (`is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区动态表';

-- 帖子点赞表 (Post Like)
DROP TABLE IF EXISTS `post_like`;
CREATE TABLE `post_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `post_id` bigint NOT NULL COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_user` (`post_id`, `user_id`),
  KEY `idx_post_id` (`post_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子点赞表';

-- 用户拉黑表 (User Block)
DROP TABLE IF EXISTS `user_block`;
CREATE TABLE `user_block` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `blocker_id` bigint NOT NULL COMMENT '拉黑方用户ID',
  `blocked_id` bigint NOT NULL COMMENT '被拉黑方用户ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_block_pair` (`blocker_id`, `blocked_id`),
  KEY `idx_blocker_id` (`blocker_id`),
  KEY `idx_blocked_id` (`blocked_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户拉黑表';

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
