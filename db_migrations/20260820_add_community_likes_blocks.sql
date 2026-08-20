-- 迁移：新增社区点赞表(post_like)与用户拉黑表(user_block)
-- 背景：社区模块新增点赞( toggle )与拉黑功能。
--   - post_like：记录 (post_id, user_id) 唯一，用于防止重复点赞、支持取消点赞，
--     并由 CommunityPostService 维护 community_post.likes_count 冗余计数。
--   - user_block：单向拉黑关系 (blocker_id, blocked_id)，
--     拉黑方的社区 Feed 会过滤掉被拉黑方的帖子。
-- 适用：已有数据的服务器 MySQL（生产 ddl-auto=validate，必须手动执行）
-- 执行：docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" craftsman_db' < db_migrations/20260820_add_community_likes_blocks.sql
-- 幂等：IF NOT EXISTS，可重复执行。

CREATE TABLE IF NOT EXISTS `post_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `post_id` bigint NOT NULL COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_user` (`post_id`, `user_id`),
  KEY `idx_post_id` (`post_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子点赞表';

CREATE TABLE IF NOT EXISTS `user_block` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `blocker_id` bigint NOT NULL COMMENT '拉黑方用户ID',
  `blocked_id` bigint NOT NULL COMMENT '被拉黑方用户ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_block_pair` (`blocker_id`, `blocked_id`),
  KEY `idx_blocker_id` (`blocker_id`),
  KEY `idx_blocked_id` (`blocked_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户拉黑表';