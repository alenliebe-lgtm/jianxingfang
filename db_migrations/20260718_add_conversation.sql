-- 迁移：新增 conversation 会话表，chat_message 加 conversation_id 并回填旧数据
-- 适用：已有数据的服务器 MySQL（生产 ddl-auto=validate，必须手动执行）
-- 执行：docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" craftsman_db' < db_migrations/20260718_add_conversation.sql

-- 1. 会话表
CREATE TABLE IF NOT EXISTS `conversation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `consumer_id` bigint NOT NULL COMMENT '买家用户ID',
  `artisan_id` bigint NOT NULL COMMENT '匠人用户ID',
  `requirement_id` bigint DEFAULT NULL COMMENT '关联定制需求(可空)',
  `last_message_id` bigint DEFAULT NULL COMMENT '最后一条消息ID',
  `last_message_preview` varchar(200) DEFAULT NULL COMMENT '最后消息预览',
  `last_message_at` datetime DEFAULT NULL COMMENT '最后消息时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pair_req` (`consumer_id`,`artisan_id`,`requirement_id`),
  KEY `idx_artisan` (`artisan_id`),
  KEY `idx_consumer` (`consumer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天会话表';

-- 2. chat_message 加 conversation_id
ALTER TABLE `chat_message`
  ADD COLUMN `conversation_id` bigint DEFAULT NULL COMMENT '关联会话ID' AFTER `id`,
  ADD KEY `idx_conversation_id` (`conversation_id`);

-- 3. 回填：按 (需求买家, 匠人, 需求) 归并旧消息到会话
--    custom_requirement.user_id 是买家，chat_message.artisan_id 是匠人，requirement_id 是需求
INSERT INTO `conversation` (`consumer_id`, `artisan_id`, `requirement_id`, `created_at`)
SELECT DISTINCT cr.user_id, cm.artisan_id, cm.requirement_id, MIN(cm.created_at)
FROM `chat_message` cm
JOIN `custom_requirement` cr ON cr.id = cm.requirement_id
WHERE cm.artisan_id IS NOT NULL AND cm.conversation_id IS NULL
GROUP BY cr.user_id, cm.artisan_id, cm.requirement_id;

-- 4. 回填 chat_message.conversation_id
UPDATE `chat_message` cm
JOIN `custom_requirement` cr ON cr.id = cm.requirement_id
JOIN `conversation` cv ON cv.consumer_id = cr.user_id AND cv.artisan_id = cm.artisan_id AND cv.requirement_id = cm.requirement_id
SET cm.conversation_id = cv.id
WHERE cm.conversation_id IS NULL AND cm.artisan_id IS NOT NULL;

-- 5. 更新会话的 last_message_* 冗余字段
UPDATE `conversation` cv
JOIN (
  SELECT conversation_id, MAX(id) AS max_id FROM chat_message WHERE conversation_id IS NOT NULL GROUP BY conversation_id
) m ON m.conversation_id = cv.id
JOIN chat_message cm ON cm.id = m.max_id
SET cv.last_message_id = cm.id,
    cv.last_message_preview = LEFT(COALESCE(cm.content, cm.image_url, ''), 200),
    cv.last_message_at = cm.created_at;