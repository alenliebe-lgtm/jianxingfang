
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
  UNIQUE KEY `uk_mobile` (`mobile`),
  KEY `idx_role_status` (`role`, `status`)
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
  `status` varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '状态: INIT, ARTISAN_INVITED, COMMUNICATING, LOCKED, PRODUCING, SHIPPED, COMPLETED, CANCELLED',
  `assigned_artisan_id` bigint DEFAULT NULL COMMENT '智能推荐后分配的匠人',
  `invited_artisan_id` bigint DEFAULT NULL COMMENT '待确认邀请的匠人',
  `visitor_info` varchar(255) DEFAULT NULL COMMENT '游客联系信息JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`),
  KEY `idx_assigned_artisan_id` (`assigned_artisan_id`),
  KEY `idx_invited_artisan_id` (`invited_artisan_id`)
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
  KEY `idx_req_artisan` (`requirement_id`, `artisan_id`),
  CONSTRAINT `chk_custom_design_quote_price` CHECK (`quote_price` > 0)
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



-- 定制订单表 (Custom Order)
DROP TABLE IF EXISTS `custom_order`;
CREATE TABLE `custom_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '定制订单ID',
  `requirement_id` bigint NOT NULL COMMENT '需求ID',
  `proposal_id` bigint DEFAULT NULL COMMENT '方案ID',
  `buyer_id` bigint NOT NULL COMMENT '买家ID',
  `artisan_id` bigint NOT NULL COMMENT '工匠ID',
  `stage` varchar(32) NOT NULL DEFAULT 'COMMUNICATING' COMMENT '订单阶段: COMMUNICATING/PRODUCING/SHIPPED/COMPLETED',
  `sub_status` varchar(64) DEFAULT NULL COMMENT '子状态(例如: 待确认/已确认)',
  `confirmation_doc_url` varchar(512) DEFAULT NULL COMMENT '双方确认的设计文档URL / 合同',
  `confirmation_notes` text COMMENT '确认备注/说明',
  `confirm_buyer_signed` tinyint NOT NULL DEFAULT '0' COMMENT '买家已确认',
  `confirm_artisan_signed` tinyint NOT NULL DEFAULT '0' COMMENT '工匠已确认',
  `confirmed_at` datetime DEFAULT NULL COMMENT '确认时间',
  `qc_required` tinyint NOT NULL DEFAULT '0' COMMENT '需要QC质检',
  `qc_passed` tinyint NOT NULL DEFAULT '0' COMMENT 'QC质检是否通过',
  `producing_started_at` datetime DEFAULT NULL COMMENT '开始生产时间',
  `shipped_at` datetime DEFAULT NULL COMMENT '发货时间',
  `delivered_at` datetime DEFAULT NULL COMMENT '收货时间',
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

-- 沟通记录表 (Communication Log)
DROP TABLE IF EXISTS `custom_communication_log`;
CREATE TABLE `custom_communication_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `requirement_id` bigint DEFAULT NULL COMMENT '需求ID',
  `sender_id` bigint NOT NULL COMMENT '发送者ID',
  `sender_role` varchar(20) DEFAULT NULL COMMENT '发送者角色: buyer/artisan/admin/system',
  `type` varchar(32) NOT NULL DEFAULT 'text' COMMENT '消息类型: text/image/voice/system/confirm/proposal',
  `content` text COMMENT '消息内容',
  `attachment_urls` json DEFAULT NULL COMMENT '附件URL JSON',
  `confirmation_points` json DEFAULT NULL COMMENT '确认要点 JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_req_id` (`requirement_id`),
  KEY `idx_sender_id` (`sender_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='沟通记录表';

-- 生产进度表 (Production Log)
DROP TABLE IF EXISTS `custom_production_log`;
CREATE TABLE `custom_production_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `artisan_id` bigint NOT NULL COMMENT '工匠ID',
  `node` varchar(64) NOT NULL COMMENT '进度节点',
  `detail` text COMMENT '详情/说明',
  `hours_spent` decimal(6,2) DEFAULT '0.00' COMMENT '工时(小时)',
  `material_batch` varchar(64) DEFAULT NULL COMMENT '物料批次',
  `media_urls` json DEFAULT NULL COMMENT '图片/视频 JSON',
  `qc_flag` tinyint NOT NULL DEFAULT '0' COMMENT '是否QC质检点',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='生产进度表';

-- 物流表 (Logistics)
DROP TABLE IF EXISTS `custom_logistics`;
CREATE TABLE `custom_logistics` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `company` varchar(64) DEFAULT NULL COMMENT '物流公司',
  `tracking_no` varchar(64) DEFAULT NULL COMMENT '运单号',
  `latest_status` varchar(128) DEFAULT NULL COMMENT '最新状态',
  `latest_time` datetime DEFAULT NULL COMMENT '最新状态时间',
  `raw_trace` json DEFAULT NULL COMMENT '原始轨迹 JSON',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_tracking_no` (`tracking_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物流表';


-- =================================================================
-- 3.5 常规订单模块 (Regular Order)
-- =================================================================

-- 常规订单主表 (Order Info)
DROP TABLE IF EXISTS `order_info`;
CREATE TABLE `order_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no` varchar(64) NOT NULL COMMENT '订单编号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `total_amount` decimal(12,2) NOT NULL COMMENT '订单总金额',
  `pay_amount` decimal(12,2) NOT NULL COMMENT '实付金额',
  `freight_amount` decimal(10,2) DEFAULT '0.00' COMMENT '运费',
  `discount_amount` decimal(10,2) DEFAULT '0.00' COMMENT '优惠金额',
  `pay_type` tinyint DEFAULT '1' COMMENT '支付方式: 1-微信, 2-支付宝, 3-银行卡',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING_PAYMENT' COMMENT '订单状态',
  `shipping_address_id` bigint DEFAULT NULL COMMENT '收货地址ID',
  `shipping_name` varchar(64) DEFAULT NULL COMMENT '收货人姓名',
  `shipping_phone` varchar(20) DEFAULT NULL COMMENT '收货人电话',
  `shipping_address` varchar(255) DEFAULT NULL COMMENT '收货地址',
  `shipped_at` datetime DEFAULT NULL COMMENT '发货时间',
  `delivered_at` datetime DEFAULT NULL COMMENT '收货时间',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `cancelled_at` datetime DEFAULT NULL COMMENT '取消时间',
  `refunded_at` datetime DEFAULT NULL COMMENT '退款时间',
  `refund_amount` decimal(10,2) DEFAULT '0.00' COMMENT '退款金额',
  `review_rating` int DEFAULT NULL COMMENT '订单评分(1-5)',
  `review_content` varchar(1000) DEFAULT NULL COMMENT '评价内容',
  `reviewed_at` datetime DEFAULT NULL COMMENT '评价时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '订单备注',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='常规订单表';

-- 订单明细表 (Order Item)
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订单明细ID',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `sku_id` bigint DEFAULT NULL COMMENT 'SKU ID',
  `artisan_id` bigint NOT NULL COMMENT '商家(匠人)ID',
  `product_name` varchar(128) NOT NULL COMMENT '商品名称(冗余)',
  `sku_specs` json DEFAULT NULL COMMENT '规格信息(冗余)',
  `product_image` varchar(255) DEFAULT NULL COMMENT '商品图片(冗余)',
  `price` decimal(10,2) NOT NULL COMMENT '单价',
  `quantity` int NOT NULL DEFAULT '1' COMMENT '数量',
  `subtotal` decimal(10,2) NOT NULL COMMENT '小计',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_product_id` (`product_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单明细表';

-- =================================================================
-- 4. 社区模块 (Community Module)
-- =================================================================

-- 社区动态/帖子表 (Community Post)
DROP TABLE IF EXISTS `community_post`;
CREATE TABLE `community_post` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `artisan_id` bigint NOT NULL COMMENT '发布者匠人ID',
  `type` varchar(32) NOT NULL COMMENT '类型: dynamic/article/course',
  `title` varchar(128) DEFAULT NULL COMMENT '标题',
  `content` varchar(4000) NOT NULL COMMENT '内容',
  `images_json` varchar(4000) DEFAULT NULL COMMENT '图片JSON',
  `tags_json` varchar(2000) DEFAULT NULL COMMENT '标签JSON',
  `price` decimal(10,2) DEFAULT NULL COMMENT '付费内容价格',
  `likes_count` int NOT NULL DEFAULT '0' COMMENT '点赞数',
  `comments_count` int NOT NULL DEFAULT '0' COMMENT '评论数',
  `audit_status` varchar(16) NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态',
  `audit_comment` varchar(500) DEFAULT NULL COMMENT '审核备注',
  `reviewed_by` bigint DEFAULT NULL COMMENT '审核人ID',
  `reviewed_at` datetime DEFAULT NULL COMMENT '审核时间',
  `is_deleted` int NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_artisan_id` (`artisan_id`)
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

-- 帖子点赞表 (Post Like)
DROP TABLE IF EXISTS `post_like`;
CREATE TABLE `post_like` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `post_id` bigint NOT NULL COMMENT '被点赞的帖子ID',
  `liked_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_like_user_post` (`user_id`, `post_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_post_id` (`post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子点赞表';

-- =================================================================
-- 5. 用户扩展表 (User Extension Tables)
-- =================================================================

-- 用户收货地址表 (User Address)
DROP TABLE IF EXISTS `user_address`;
CREATE TABLE `user_address` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `receiver_name` varchar(64) NOT NULL COMMENT '收货人姓名',
  `mobile` varchar(20) NOT NULL COMMENT '手机号',
  `region` varchar(128) DEFAULT NULL COMMENT '省市区',
  `detail_address` varchar(255) NOT NULL COMMENT '详细地址',
  `postal_code` varchar(16) DEFAULT NULL COMMENT '邮政编码',
  `label` varchar(32) DEFAULT NULL COMMENT '地址标签(家/公司)',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '是否默认: 0-否, 1-是',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户收货地址表';

-- 用户收藏商品表 (User Favorite Product)
DROP TABLE IF EXISTS `user_favorite_product`;
CREATE TABLE `user_favorite_product` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_favorite_product` (`user_id`, `product_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户收藏商品表';

-- 用户浏览记录表 (User Product View)
-- 用户关注匠人表 (User Follow Artisan)
DROP TABLE IF EXISTS `user_follow_artisan`;
CREATE TABLE `user_follow_artisan` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `artisan_id` bigint NOT NULL COMMENT '关注的匠人ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_follow_artisan` (`user_id`, `artisan_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户关注匠人表';

-- User Product View
DROP TABLE IF EXISTS `user_product_view`;
CREATE TABLE `user_product_view` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `view_count` int NOT NULL DEFAULT '0' COMMENT '浏览次数',
  `first_viewed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '首次浏览时间',
  `last_viewed_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近浏览时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_product_view` (`user_id`, `product_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户浏览记录表';

-- 购物车表 (Cart Item)
DROP TABLE IF EXISTS `cart_item`;
CREATE TABLE `cart_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `sku_id` bigint DEFAULT NULL COMMENT 'SKU ID',
  `quantity` int NOT NULL DEFAULT '1' COMMENT '数量',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='购物车表';

-- 聊天消息表 (Chat Message)
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `requirement_id` bigint NOT NULL COMMENT '定制需求ID',
  `sender_id` bigint NOT NULL COMMENT '发送者ID',
  `artisan_id` bigint DEFAULT NULL COMMENT '匠人ID',
  `type` varchar(16) NOT NULL DEFAULT 'text' COMMENT '消息类型: text/image/proposal',
  `content` text COMMENT '消息内容',
  `image_url` varchar(512) DEFAULT NULL COMMENT '图片URL',
  `is_read` tinyint NOT NULL DEFAULT '0' COMMENT '是否已读: 0-未读, 1-已读',
  `proposal_id` bigint DEFAULT NULL COMMENT '方案ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_requirement_id` (`requirement_id`),
  KEY `idx_sender_id` (`sender_id`),
  KEY `idx_artisan_id` (`artisan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天消息表';

-- =================================================================
-- 6. 广告位模块 (Ad Module)
-- =================================================================

-- 广告位表 (Ad Position)
DROP TABLE IF EXISTS `ad_position`;
CREATE TABLE `ad_position` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `position_code` varchar(50) NOT NULL COMMENT '位置编码(唯一标识)',
  `position_name` varchar(100) NOT NULL COMMENT '位置名称',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态: 0-禁用, 1-启用',
  `sort_order` int DEFAULT '0' COMMENT '排序值',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_position_code` (`position_code`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='广告位表';

-- 广告内容表 (Ad Content)
DROP TABLE IF EXISTS `ad_content`;
CREATE TABLE `ad_content` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `position_id` bigint NOT NULL COMMENT '关联广告位ID',
  `title` varchar(200) NOT NULL COMMENT '广告标题',
  `image_url` varchar(500) NOT NULL COMMENT '图片URL',
  `link_url` varchar(500) DEFAULT NULL COMMENT '跳转链接',
  `link_type` varchar(32) DEFAULT NULL COMMENT '链接类型: product/category/url',
  `link_target` bigint DEFAULT NULL COMMENT '链接目标ID(如商品ID)',
  `start_time` datetime DEFAULT NULL COMMENT '生效开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '生效结束时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态: 0-禁用, 1-启用',
  `sort_order` int DEFAULT '0' COMMENT '排序值',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  KEY `idx_position_id` (`position_id`),
  KEY `idx_status` (`status`),
  KEY `idx_time_range` (`start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='广告内容表';

-- =================================================================
-- 7. 运营管理模块 (Operations Management)
-- =================================================================

-- 商品标签表 (Product Tag)
DROP TABLE IF EXISTS `product_tag`;
CREATE TABLE `product_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(32) NOT NULL COMMENT '标签名称',
  `use_count` int DEFAULT '0' COMMENT '使用次数',
  `sort_order` int DEFAULT '0' COMMENT '排序',
  `status` tinyint DEFAULT '1' COMMENT '状态: 0-禁用, 1-启用',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品标签表';

DROP TABLE IF EXISTS `artisan_settlement`;
DROP TABLE IF EXISTS `finance_transaction`;

-- 资金流水表 (Finance Transaction)
CREATE TABLE `finance_transaction` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单ID',
  `order_no` varchar(64) DEFAULT NULL COMMENT '订单编号',
  `type` varchar(32) NOT NULL COMMENT '类型: ORDER_INCOME/SETTLEMENT_OUT/PLATFORM_FEE/REFUND',
  `amount` decimal(12,2) DEFAULT NULL COMMENT '金额',
  `artisan_id` bigint DEFAULT NULL COMMENT '匠人ID(结算时)',
  `artisan_name` varchar(64) DEFAULT NULL COMMENT '匠人名称',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_type` (`type`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资金流水表';

-- 匠人结算表 (Artisan Settlement)
CREATE TABLE `artisan_settlement` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `settlement_no` varchar(64) NOT NULL COMMENT '结算单号',
  `artisan_id` bigint NOT NULL COMMENT '匠人ID',
  `artisan_name` varchar(64) NOT NULL COMMENT '匠人名称',
  `amount` decimal(12,2) NOT NULL COMMENT '结算金额',
  `order_count` int DEFAULT '0' COMMENT '关联订单数',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '状态: PENDING/PROCESSING/COMPLETED',
  `applied_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_settlement_no` (`settlement_no`),
  KEY `idx_artisan_id` (`artisan_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='匠人结算表';

SET FOREIGN_KEY_CHECKS = 1;
