-- 迁移：为 order_info 表新增收货信息字段
-- 适用：已有数据的服务器 MySQL（生产为 ddl-auto=validate，必须手动执行）
-- 执行：docker compose exec -T mysql mysql -uroot -p"$DB_PASSWORD" craftsman_db < db_migrations/20260718_add_order_shipping.sql
-- 注意：先加可空列并回填历史行，再改为 NOT NULL，避免已有数据加 NOT NULL 列失败。

ALTER TABLE `order_info`
  ADD COLUMN `receiver_name` VARCHAR(50) NULL COMMENT '收货人姓名' AFTER `reviewed_at`,
  ADD COLUMN `receiver_phone` VARCHAR(20) NULL COMMENT '收货人电话' AFTER `receiver_name`,
  ADD COLUMN `shipping_address` VARCHAR(255) NULL COMMENT '收货地址' AFTER `receiver_phone`,
  ADD COLUMN `remark` VARCHAR(500) NULL COMMENT '订单备注' AFTER `shipping_address`;

-- 回填历史订单的收货信息（历史订单无收货信息，给占位值）
UPDATE `order_info`
SET `receiver_name` = COALESCE(NULLIF(`receiver_name`, ''), '未知'),
    `receiver_phone` = COALESCE(NULLIF(`receiver_phone`, ''), '00000000000'),
    `shipping_address` = COALESCE(NULLIF(`shipping_address`, ''), '未知')
WHERE `receiver_name` IS NULL OR `receiver_phone` IS NULL OR `shipping_address` IS NULL;

-- 回填完成后收紧为 NOT NULL
ALTER TABLE `order_info`
  MODIFY COLUMN `receiver_name` VARCHAR(50) NOT NULL COMMENT '收货人姓名',
  MODIFY COLUMN `receiver_phone` VARCHAR(20) NOT NULL COMMENT '收货人电话',
  MODIFY COLUMN `shipping_address` VARCHAR(255) NOT NULL COMMENT '收货地址';