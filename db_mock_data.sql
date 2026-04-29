-- =================================================================
-- 匠心坊 (Craftsman Workshop) - 真实业务测试数据初始化脚本
-- 用途：提供演示和测试使用的优质、逼真的数据，替换系统中的空缺位
-- =================================================================
-- 请先确保已执行过 db_schema.sql，以防表不存在
-- 所有用户默认密码均可先暂定为: 123456 (如果后端强校验BCrypt，建议在后台用注册接口注册后手动改库)

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------
-- 1. 真实商品标签 (Tag)
-- ---------------------------------------------------
TRUNCATE TABLE `product_tag`;
INSERT INTO `product_tag` (`id`, `name`, `use_count`, `sort_order`, `status`) VALUES
(1, '纯手工打造', 8, 1, 1),
(2, '支持个性定制', 5, 2, 1),
(3, '非遗传承技艺', 3, 3, 1),
(4, '限量孤品', 2, 4, 1),
(5, '典雅送礼', 10, 5, 1),
(6, '东方禅意', 6, 6, 1);

-- ---------------------------------------------------
-- 2. 商品分类树 (Categories) - 三级结构
-- ---------------------------------------------------
TRUNCATE TABLE `product_category`;
INSERT INTO `product_category` (`id`, `parent_id`, `name`, `level`, `sort_order`) VALUES
(1, 0, '陶瓷臻品', 1, 1),
(2, 0, '手工皮具', 1, 2),
(3, 0, '木艺雕刻', 1, 3),

-- 陶瓷二级
(11, 1, '茶具套装', 2, 1),
(12, 1, '花器摆件', 2, 2),
(13, 1, '紫砂名家', 2, 3),

-- 皮具二级
(21, 2, '男士包袋', 2, 1),
(22, 2, '皮雕挂饰', 2, 2),

-- 木艺二级
(31, 3, '茶盘席镇', 2, 1),
(32, 3, '木作家具', 2, 2);

-- ---------------------------------------------------
-- 3. 匠人及档案信息 (Artisans)
-- ---------------------------------------------------
-- 备注：role 2 为手工艺人
TRUNCATE TABLE `sys_user`;
TRUNCATE TABLE `artisan_profile`;

-- ---------------------------------------------------
-- 4. 管理员账号 (Admin)
-- ---------------------------------------------------
-- 备注：role 0 为管理员
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `role`, `status`) VALUES
(1, 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '系统管理员', 0, 1);

-- 匠人1：陶瓷大师
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `avatar`, `role`, `status`) VALUES
(101, 'artisan_qian', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '浅草窑·宋隐', 'https://images.unsplash.com/photo-1544723795-3fb6469f5b39?auto=format&fit=crop&w=200&q=80', 2, 1);
INSERT INTO `artisan_profile` (`user_id`, `real_name`, `title`, `skills`, `years_of_exp`, `bio`, `verify_status`) VALUES
(101, '宋晓', '江西省高级陶瓷工艺师', '["青花瓷绘制", "汝窑烧制", "柴窑"]', 15, '生于景德镇制瓷世家，专攻宋代青花技法，追求“雨过天晴云破处”的自然釉色。', 1);

-- 匠人2：紫砂传人
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `avatar`, `role`, `status`) VALUES
(102, 'artisan_zisha', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '吴越砂堂', 'https://images.unsplash.com/photo-1599566150163-29194dcaad36?auto=format&fit=crop&w=200&q=80', 2, 1);
INSERT INTO `artisan_profile` (`user_id`, `real_name`, `title`, `skills`, `years_of_exp`, `bio`, `verify_status`) VALUES
(102, '吴明生', '宜兴市优秀青年陶艺家', '["全手工拍打成型", "原矿底槽清"]', 22, '坚持不借助模具，每一把紫砂壶皆从一块泥开始，用岁月将其拍打成立体的诗意。', 1);

-- 匠人3：手工皮匠
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `avatar`, `role`, `status`) VALUES
(103, 'artisan_leather', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '老李皮制所', 'https://images.unsplash.com/photo-1552058544-f2b08422138a?auto=format&fit=crop&w=200&q=80', 2, 1);
INSERT INTO `artisan_profile` (`user_id`, `real_name`, `title`, `skills`, `years_of_exp`, `bio`, `verify_status`) VALUES
(103, '李大山', '独立手工皮具设计师', '["植鞣牛皮雕花", "马鞍针法手工缝制"]', 8, '从城市白领转行的皮具痴迷者，坚信用心缝制的皮包能随着主人的成长一起变老，沉淀独有的质感。', 1);

-- ---------------------------------------------------
-- 4. 充实的真实商品数据 (Products)
-- ---------------------------------------------------
TRUNCATE TABLE `product`;

-- 陶瓷商品
INSERT INTO `product` (`id`, `artisan_id`, `category_id`, `name`, `sub_title`, `type`, `main_images`, `price_min`, `status`, `sales_count`) VALUES
(1001, 101, 11, '【浅草窑】手绘青花缠枝莲纹品茗杯', '仿古器型，莹润如玉的品茗感受', 1, '["https://images.unsplash.com/photo-1610701596007-11502861dcfa?auto=format&fit=crop&w=600&q=80"]', 298.00, 1, 45),
(1002, 101, 12, '汝窑天青釉水仙盆 花器摆件', '雨过天晴云破处，这般颜色做将来', 1, '["https://images.unsplash.com/photo-1578500494198-246f612d3b3d?auto=format&fit=crop&w=600&q=80"]', 1280.00, 1, 12),

-- 紫砂商品
(1003, 102, 13, '【吴越砂堂】原矿紫泥 纯全手工 景舟石瓢', '线条骨肉亭匀，泥料极佳', 2, '["https://images.unsplash.com/photo-1582213782179-e0d53f98f2ca?auto=format&fit=crop&w=600&q=80"]', 3500.00, 1, 8),
(1004, 102, 13, '【支持刻字定制】手工段泥供春壶', '提供底款及壶腹书画双刀刻字', 2, '["https://plus.unsplash.com/premium_photo-1664303350317-0d5bfa4a0701?auto=format&fit=crop&w=600&q=80"]', 1850.00, 1, 23),

-- 皮具商品
(1005, 103, 21, '意大利植鞣皮 纯手工复古邮差包', '擦色工艺，越用越有质感、包浆感', 1, '["https://images.unsplash.com/photo-1590874103328-eac38a683ce7?auto=format&fit=crop&w=600&q=80"]', 850.00, 1, 125),
(1006, 103, 21, '极简无内衬黄铜托特包 (可压印英文)', '大容量通勤神器，终身免费保养', 2, '["https://images.unsplash.com/photo-1559564295-d8aa7117e6be?auto=format&fit=crop&w=600&q=80"]', 520.00, 1, 310);

-- 添加商品标签关联说明：我们在Java业务层是取 tags_json 字段的，补充更新上去
UPDATE `product` SET tags_json = '["纯手工打造", "东方禅意"]' WHERE id = 1001;
UPDATE `product` SET tags_json = '["限量孤品", "非遗传承技艺"]' WHERE id = 1002;
UPDATE `product` SET tags_json = '["典雅送礼", "纯手工打造"]' WHERE id = 1003;
UPDATE `product` SET tags_json = '["支持个性定制"]' WHERE id = 1004;
UPDATE `product` SET tags_json = '["纯手工打造"]' WHERE id = 1005;
UPDATE `product` SET tags_json = '["支持个性定制"]' WHERE id = 1006;

-- ---------------------------------------------------
-- 5. 社区动态示例 (Community Posts)
-- ---------------------------------------------------
TRUNCATE TABLE `community_post`;
INSERT INTO `community_post` (`id`, `artisan_id`, `type`, `title`, `content`, `images_json`, `likes_count`, `comments_count`, `audit_status`, `is_deleted`) VALUES
(1, 101, 'dynamic', '今日开窑大吉', '经过72小时的入窑柴烧，这批青花终于与各位见面。火的艺术总是充满着随机与惊喜...', '["https://images.unsplash.com/photo-1620392348545-c49caccfd136?auto=format&fit=crop&w=600&q=80"]', 156, 30, 'APPROVED', 0),
(2, 102, 'article', '教你如何辨别真正的原矿紫砂', '现在市场上有很多化工壶，教大家三个简单的辨别方法：一听声音、二看星光、三摸手感。真正的紫砂应该是...', '["https://images.unsplash.com/photo-1621509376643-fc05ea07e268?auto=format&fit=crop&w=600&q=80"]', 320, 85, 'APPROVED', 0),
(3, 103, 'dynamic', '新尝试：马鞍针法', '一针一线，缝入的不仅是麻线，更是对岁月的敬畏之心。今天的进度非常顺利。', '["https://images.unsplash.com/photo-1628157588553-5eeea00af15c?auto=format&fit=crop&w=600&q=80"]', 89, 12, 'APPROVED', 0);
-- 追加帖子 4-12（将总数补充至 12 条，满足答辩验收目标 10+ 条）
INSERT INTO `community_post` (`id`, `artisan_id`, `type`, `title`, `content`, `images_json`, `likes_count`, `comments_count`, `audit_status`, `is_deleted`) VALUES
(4,  101, 'article',  '青花工艺的釉下五彩：一场与火的对话',      '很多人以为青花只有蓝白两色，其实釉下世界远比肉眼所见丰富。今天聊聊"釉下五彩"与传统青花的异同，以及为什么入窑前的每一步都决定了出窑后的命运。', '["https://images.unsplash.com/photo-1565193566173-7a0ee3dbe261?auto=format&fit=crop&w=600&q=80"]', 412,  67, 'APPROVED', 0),
(5,  101, 'dynamic',  '新作预览：素胚勾青',                       '一件器物的灵魂往往在未曾上釉之前。今天分享一组还未入窑的素胚照片，看看手绘纹路在这个阶段有多细腻。',                                                    '["https://images.unsplash.com/photo-1578500494198-246f612d3b3d?auto=format&fit=crop&w=600&q=80"]', 203,  41, 'APPROVED', 0),
(6,  102, 'course',   '紫砂全手工壶入门：从泥料到成型（第一讲）', '本教程面向零基础爱好者。第一讲先了解原矿紫砂和调砂的基本概念，以及为何全手工拍打成型的壶比模具壶更值得收藏。全系列共5讲，欢迎持续关注。',             '["https://images.unsplash.com/photo-1582213782179-e0d53f98f2ca?auto=format&fit=crop&w=600&q=80"]', 548, 112, 'APPROVED', 0),
(7,  102, 'dynamic',  '一把壶的诞生：从泥饼到出窑',               '今天记录一把"子冶石瓢"从打泥片到烧成的全过程，大约历时14天。每一道工序都不敢懈怠，因为紫砂不会说谎。',                                                    '["https://images.unsplash.com/photo-1504197832061-98180058e798?auto=format&fit=crop&w=600&q=80"]', 275,  56, 'APPROVED', 0),
(8,  102, 'article',  '养壶之道：让紫砂与茶汤共同生长',           '一把好壶是用茶养出来的，而不是用茶叶硬泡的。本文分享22年养壶经验中的几个核心原则，以及最常见的几种错误养法。',                                              '["https://images.unsplash.com/photo-1556679343-c7306c1976bc?auto=format&fit=crop&w=600&q=80"]', 687, 134, 'APPROVED', 0),
(9,  103, 'course',   '植鞣皮革保养全攻略：让它比你更长寿',       '植鞣皮是有记忆的材料。正确保养，它会记住你每次的用力方式，包浆出独属于你的光泽；错误对待，它也会忠实地记录每道疏忽留下的痕迹。',                         '["https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=600&q=80"]', 390,  78, 'APPROVED', 0),
(10, 103, 'article',  '为什么我放弃互联网回乡做皮匠',             '很多人问我，在互联网公司做了8年产品经理，为什么选择转行去做一个皮匠。这篇文章是我给所有问过这个问题的人写的答案。',                                       '["https://images.unsplash.com/photo-1559564295-d8aa7117e6be?auto=format&fit=crop&w=600&q=80"]', 923, 198, 'APPROVED', 0),
(11, 103, 'dynamic',  '今日新品：哑光蜡黑卡其托特',               '深蜡面处理，使皮面哑光而不黯淡，光是放在桌上就很治愈。限量制作8件，已接受预定。感谢大家一直以来的支持！',                                                    '["https://images.unsplash.com/photo-1590874103328-eac38a683ce7?auto=format&fit=crop&w=600&q=80"]', 178,  34, 'APPROVED', 0),
(12, 101, 'dynamic',  '师父的话：火不是你的工具，你才是火的工具', '整理出父亲在我20岁时说的一段话的录音。他说，陶瓷是你和火共同完成的作品，你只是起了一个头，剩下的交给窑神。今天听来仍觉振聋发聩。',                       '["https://images.unsplash.com/photo-1565193566173-7a0ee3dbe261?auto=format&fit=crop&w=600&q=80"]', 512,  89, 'APPROVED', 0);

SET FOREIGN_KEY_CHECKS = 1;
-- 数据初始化完毕，登录前端页面刷新查看效果！
