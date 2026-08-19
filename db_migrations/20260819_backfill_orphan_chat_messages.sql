-- 迁移：回填服务端生成消息（系统通知 / 方案通知）遗留的 conversation_id 空值
-- 背景：ChatService 的 sendTextMessage / sendImageMessage / sendProposalNotification
--       原先只写 requirement_id + artisan_id，不写 conversation_id。而前端只按
--       conversation_id 读消息（GET /api/chat/conversations/{id}/messages），
--       因此这些消息全部成了孤儿：已入库但任何人都看不到。
--       典型症状：匠人发的设计方案在聊天窗口里不显示（"发送不出定制方案"）。
-- 代码侧已修复：三个写入方法现在都会解析并挂上 conversation_id，本迁移只负责修历史数据。
-- 适用：已有数据的服务器 MySQL（生产 ddl-auto=validate，必须手动执行）
-- 执行：docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" craftsman_db' < db_migrations/20260819_backfill_orphan_chat_messages.sql
-- 幂等：可重复执行（只处理 conversation_id IS NULL 的行）

-- 1. 为孤儿消息补建缺失的会话
--    只处理 user_id > 0 的需求：游客需求用 user_id=0 作哨兵值，0 不是真实用户，
--    建出来的会话在列表里会显示成"未知用户"的幽灵会话。
INSERT INTO `conversation` (`consumer_id`, `artisan_id`, `requirement_id`, `created_at`)
SELECT cr.user_id, cm.artisan_id, cm.requirement_id, MIN(cm.created_at)
FROM `chat_message` cm
JOIN `custom_requirement` cr ON cr.id = cm.requirement_id
LEFT JOIN `conversation` cv
       ON cv.consumer_id = cr.user_id
      AND cv.artisan_id = cm.artisan_id
      AND cv.requirement_id = cm.requirement_id
WHERE cm.conversation_id IS NULL
  AND cm.artisan_id IS NOT NULL
  AND cr.user_id > 0
  AND cr.user_id <> cm.artisan_id
  AND cv.id IS NULL
GROUP BY cr.user_id, cm.artisan_id, cm.requirement_id;

-- 2. 把孤儿消息挂到对应会话上
UPDATE `chat_message` cm
JOIN `custom_requirement` cr ON cr.id = cm.requirement_id
JOIN `conversation` cv
     ON cv.consumer_id = cr.user_id
    AND cv.artisan_id = cm.artisan_id
    AND cv.requirement_id = cm.requirement_id
SET cm.conversation_id = cv.id
WHERE cm.conversation_id IS NULL
  AND cm.artisan_id IS NOT NULL
  AND cr.user_id > 0;

-- 3. 重算受影响会话的 last_message_* 冗余字段
--    （原先方案通知不调用 touchConversation，会话预览/排序时间可能停留在更早的消息上）
UPDATE `conversation` cv
JOIN (
  SELECT conversation_id, MAX(id) AS max_id
  FROM `chat_message`
  WHERE conversation_id IS NOT NULL
  GROUP BY conversation_id
) m ON m.conversation_id = cv.id
JOIN `chat_message` cm ON cm.id = m.max_id
SET cv.last_message_id = cm.id,
    cv.last_message_preview = LEFT(COALESCE(NULLIF(cm.content, ''), cm.image_url, cm.type), 200),
    cv.last_message_at = cm.created_at;

-- 4. 校验：剩余孤儿应只有游客需求(user_id=0)产生的消息
SELECT COUNT(*) AS remaining_orphans FROM `chat_message` WHERE `conversation_id` IS NULL;
