SET NAMES utf8mb4;

UPDATE product
SET
    name = '青瓷品茗对杯',
    sub_title = '温润青瓷釉色，适合日常品茶与安静餐桌陈设。',
    detail_html = '<h3>工艺说明</h3><p>高温烧制成型，杯壁轻薄顺手，口沿打磨细腻。</p><h3>材质说明</h3><p>高岭土胎体配合矿物青釉，色泽温润自然。</p><h3>适用场景</h3><p>茶席、书房角落与小型礼赠场景都很合适。</p>',
    material_json = JSON_ARRAY('高岭土', '矿物青釉'),
    style = '东方禅意',
    tags_json = JSON_ARRAY('非遗传承技艺', '东方禅意')
WHERE is_deleted = 0 AND name = 'Demo Celadon Tea Cup Set';

UPDATE product
SET
    name = '月白长颈花器',
    sub_title = '修长瓶身适合鲜花与枯枝，摆在玄关或客厅都很出彩。',
    detail_html = '<h3>工艺说明</h3><p>手工拉坯塑形，釉面流动自然，支持尺寸微调定制。</p><h3>材质说明</h3><p>细白瓷胎搭配月白釉，气质清雅柔和。</p><h3>适用场景</h3><p>玄关陈设、客厅插花与民宿软装都能轻松搭配。</p>',
    material_json = JSON_ARRAY('瓷土', '月白釉'),
    style = '新中式',
    tags_json = JSON_ARRAY('支持个性定制', '东方禅意')
WHERE is_deleted = 0 AND name = 'Demo Moon White Flower Vase';

UPDATE product
SET
    name = '原矿紫砂公道杯',
    sub_title = '出汤顺畅、泥料亲和，适合个人茶席与待客分茶。',
    detail_html = '<h3>工艺说明</h3><p>采用传统手工拍打成型，器形稳重，出水顺畅利落。</p><h3>材质说明</h3><p>原矿紫砂泥料透气性佳，手感温润细腻。</p><h3>适用场景</h3><p>日常茶聚、入门收藏与雅致礼赠都很合适。</p>',
    material_json = JSON_ARRAY('原矿紫砂', '手工抛光'),
    style = '文人茶器',
    tags_json = JSON_ARRAY('非遗传承技艺', '匠人定制')
WHERE is_deleted = 0 AND name = 'Demo Zisha Fair Cup';

UPDATE product
SET
    name = '植鞣革通勤托特包',
    sub_title = '包型挺括能装电脑与资料，适合通勤、出行与日常收纳。',
    detail_html = '<h3>工艺说明</h3><p>整张皮裁片后手工缝制，边缘反复封边打磨，越用越有质感。</p><h3>材质说明</h3><p>植鞣牛皮配合黄铜五金，耐用且有自然油润感。</p><h3>适用场景</h3><p>城市通勤、短途出差与高质感礼赠都很实用。</p>',
    material_json = JSON_ARRAY('植鞣牛皮', '黄铜五金'),
    style = '复古皮具',
    tags_json = JSON_ARRAY('非遗传承技艺', '匠人定制')
WHERE is_deleted = 0 AND name = 'Demo Leather Tote Bag';

UPDATE product
SET
    name = '极简斜挎小方包',
    sub_title = '轻巧包身可放手机钥匙，适合短途出门和日常轻装搭配。',
    detail_html = '<h3>工艺说明</h3><p>线条简洁，肩带长度与细节配色都支持个性化调整。</p><h3>材质说明</h3><p>头层牛皮搭配棉质内里，包身轻盈但有型。</p><h3>适用场景</h3><p>周末出游、城市漫步与情侣搭配都很合适。</p>',
    material_json = JSON_ARRAY('头层牛皮', '棉质内里'),
    style = '极简通勤',
    tags_json = JSON_ARRAY('支持个性定制', '匠人定制')
WHERE is_deleted = 0 AND name = 'Demo Crossbody Mini Bag';

UPDATE product
SET
    name = '手工皮雕钥匙挂饰',
    sub_title = '小巧皮件适合挂包与挂钥匙，也很适合作为随手礼。',
    detail_html = '<h3>工艺说明</h3><p>手工压印纹样并进行分层染色，边缘圆润细致，触感舒适。</p><h3>材质说明</h3><p>植鞣革搭配黄铜扣件，耐用且有自然复古气息。</p><h3>适用场景</h3><p>礼盒搭配、日常小配饰与桌面点缀都很实用。</p>',
    material_json = JSON_ARRAY('植鞣革', '黄铜挂扣'),
    style = '复古配饰',
    tags_json = JSON_ARRAY('支持个性定制', '非遗传承技艺')
WHERE is_deleted = 0 AND name = 'Demo Leather Key Charm';

UPDATE product
SET
    name = '乌木茶盘席镇套组',
    sub_title = '木纹沉稳、比例紧凑，适合安静茶席与书房陈列。',
    detail_html = '<h3>工艺说明</h3><p>整木塑形后反复打磨，上木蜡油养护，质感温润沉静。</p><h3>材质说明</h3><p>乌木主材搭配少量黄铜细节，整体稳重雅致。</p><h3>适用场景</h3><p>茶席陈设、书房摆件与文化礼赠都很有分量。</p>',
    material_json = JSON_ARRAY('乌木', '木蜡油'),
    style = '茶席木作',
    tags_json = JSON_ARRAY('东方禅意', '非遗传承技艺')
WHERE is_deleted = 0 AND name = 'Demo Ebony Tea Tray Weight Set';

UPDATE product
SET
    name = '黑胡桃木点心托盘',
    sub_title = '轻巧托盘适合水果点心与下午茶，让餐桌更有手作温度。',
    detail_html = '<h3>工艺说明</h3><p>参考榫卯结构进行拼接，边缘圆角细磨，表面采用食品级木油处理。</p><h3>材质说明</h3><p>黑胡桃木纹理清晰，手感细腻自然。</p><h3>适用场景</h3><p>家庭茶歇、零食盛放与礼盒组合都很适合。</p>',
    material_json = JSON_ARRAY('黑胡桃木', '食品级木油'),
    style = '自然家居',
    tags_json = JSON_ARRAY('纯手工打造', '东方禅意')
WHERE is_deleted = 0 AND name = 'Demo Walnut Dessert Tray';

UPDATE product
SET
    name = '白蜡木边几',
    sub_title = '体积灵活，适合沙发边、卧室角落与阅读区搭配使用。',
    detail_html = '<h3>工艺说明</h3><p>框架拼接稳固，支持尺寸细调，适合不同户型空间。</p><h3>材质说明</h3><p>白蜡木板材搭配开放式涂装，保留自然木纹呼吸感。</p><h3>适用场景</h3><p>客厅边几、床边置物与民宿软装都很合适。</p>',
    material_json = JSON_ARRAY('白蜡木', '开放式木器涂装'),
    style = '北欧木作',
    tags_json = JSON_ARRAY('支持个性定制', '匠人定制')
WHERE is_deleted = 0 AND name = 'Demo Ash Wood Side Table';

UPDATE product
SET
    name = '原木小圆凳',
    sub_title = '小巧实用，可作换鞋凳、花架或阅读角临时坐具。',
    detail_html = '<h3>工艺说明</h3><p>整体多轮打磨，边角圆润，表面使用环保涂层耐看耐用。</p><h3>材质说明</h3><p>榉木主材配合低气味保护漆，触感细腻安心。</p><h3>适用场景</h3><p>玄关、阳台角落与儿童阅读空间都能轻松使用。</p>',
    material_json = JSON_ARRAY('榉木', '环保涂层'),
    style = '温润木感',
    tags_json = JSON_ARRAY('纯手工打造', '东方禅意')
WHERE is_deleted = 0 AND name = 'Demo Solid Wood Stool';

INSERT INTO product (
    artisan_id,
    category_id,
    name,
    sub_title,
    type,
    main_images,
    detail_html,
    material_json,
    style,
    tags_json,
    price_min,
    status,
    sales_count,
    is_deleted
)
SELECT *
FROM (
    SELECT
        104 AS artisan_id,
        11 AS category_id,
        '青瓷品茗对杯' AS name,
        '温润青瓷釉色，适合日常品茶与安静餐桌陈设。' AS sub_title,
        1 AS type,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1515823662972-da6a2e4d3002?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1200&q=80'
        ) AS main_images,
        '<h3>工艺说明</h3><p>高温烧制成型，杯壁轻薄顺手，口沿打磨细腻。</p><h3>材质说明</h3><p>高岭土胎体配合矿物青釉，色泽温润自然。</p><h3>适用场景</h3><p>茶席、书房角落与小型礼赠场景都很合适。</p>' AS detail_html,
        JSON_ARRAY('高岭土', '矿物青釉') AS material_json,
        '东方禅意' AS style,
        JSON_ARRAY('非遗传承技艺', '东方禅意') AS tags_json,
        268.00 AS price_min,
        1 AS status,
        19 AS sales_count,
        0 AS is_deleted
    UNION ALL
    SELECT
        104, 12, '月白长颈花器', '修长瓶身适合鲜花与枯枝，摆在玄关或客厅都很出彩。', 2,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1463320726281-696a485928c7?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1452860606245-08befc0ff44b?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>手工拉坯塑形，釉面流动自然，支持尺寸微调定制。</p><h3>材质说明</h3><p>细白瓷胎搭配月白釉，气质清雅柔和。</p><h3>适用场景</h3><p>玄关陈设、客厅插花与民宿软装都能轻松搭配。</p>',
        JSON_ARRAY('瓷土', '月白釉'),
        '新中式',
        JSON_ARRAY('支持个性定制', '东方禅意'),
        459.00,
        1,
        12,
        0
    UNION ALL
    SELECT
        104, 13, '原矿紫砂公道杯', '出汤顺畅、泥料亲和，适合个人茶席与待客分茶。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1514228742587-6b1558fcf93a?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1481391032119-d89fee407e44?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>采用传统手工拍打成型，器形稳重，出水顺畅利落。</p><h3>材质说明</h3><p>原矿紫砂泥料透气性佳，手感温润细腻。</p><h3>适用场景</h3><p>日常茶聚、入门收藏与雅致礼赠都很合适。</p>',
        JSON_ARRAY('原矿紫砂', '手工抛光'),
        '文人茶器',
        JSON_ARRAY('非遗传承技艺', '匠人定制'),
        980.00,
        1,
        8,
        0
    UNION ALL
    SELECT
        207, 21, '植鞣革通勤托特包', '包型挺括能装电脑与资料，适合通勤、出行与日常收纳。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1548036328-c9fa89d128fa?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1591561954557-26941169b49e?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>整张皮裁片后手工缝制，边缘反复封边打磨，越用越有质感。</p><h3>材质说明</h3><p>植鞣牛皮配合黄铜五金，耐用且有自然油润感。</p><h3>适用场景</h3><p>城市通勤、短途出差与高质感礼赠都很实用。</p>',
        JSON_ARRAY('植鞣牛皮', '黄铜五金'),
        '复古皮具',
        JSON_ARRAY('非遗传承技艺', '匠人定制'),
        1280.00,
        1,
        15,
        0
    UNION ALL
    SELECT
        207, 21, '极简斜挎小方包', '轻巧包身可放手机钥匙，适合短途出门和日常轻装搭配。', 2,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1584917865442-de89df76afd3?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>线条简洁，肩带长度与细节配色都支持个性化调整。</p><h3>材质说明</h3><p>头层牛皮搭配棉质内里，包身轻盈但有型。</p><h3>适用场景</h3><p>周末出游、城市漫步与情侣搭配都很合适。</p>',
        JSON_ARRAY('头层牛皮', '棉质内里'),
        '极简通勤',
        JSON_ARRAY('支持个性定制', '匠人定制'),
        699.00,
        1,
        9,
        0
    UNION ALL
    SELECT
        207, 22, '手工皮雕钥匙挂饰', '小巧皮件适合挂包与挂钥匙，也很适合作为随手礼。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1523170335258-f5ed11844a49?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>手工压印纹样并进行分层染色，边缘圆润细致，触感舒适。</p><h3>材质说明</h3><p>植鞣革搭配黄铜扣件，耐用且有自然复古气息。</p><h3>适用场景</h3><p>礼盒搭配、日常小配饰与桌面点缀都很实用。</p>',
        JSON_ARRAY('植鞣革', '黄铜挂扣'),
        '复古配饰',
        JSON_ARRAY('支持个性定制', '非遗传承技艺'),
        168.00,
        1,
        23,
        0
    UNION ALL
    SELECT
        104, 31, '乌木茶盘席镇套组', '木纹沉稳、比例紧凑，适合安静茶席与书房陈列。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1445116572660-236099ec97a0?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>整木塑形后反复打磨，上木蜡油养护，质感温润沉静。</p><h3>材质说明</h3><p>乌木主材搭配少量黄铜细节，整体稳重雅致。</p><h3>适用场景</h3><p>茶席陈设、书房摆件与文化礼赠都很有分量。</p>',
        JSON_ARRAY('乌木', '木蜡油'),
        '茶席木作',
        JSON_ARRAY('东方禅意', '非遗传承技艺'),
        520.00,
        1,
        11,
        0
    UNION ALL
    SELECT
        104, 31, '黑胡桃木点心托盘', '轻巧托盘适合水果点心与下午茶，让餐桌更有手作温度。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1464306076886-da185f6a9d05?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>参考榫卯结构进行拼接，边缘圆角细磨，表面采用食品级木油处理。</p><h3>材质说明</h3><p>黑胡桃木纹理清晰，手感细腻自然。</p><h3>适用场景</h3><p>家庭茶歇、零食盛放与礼盒组合都很适合。</p>',
        JSON_ARRAY('黑胡桃木', '食品级木油'),
        '自然家居',
        JSON_ARRAY('纯手工打造', '东方禅意'),
        238.00,
        1,
        17,
        0
    UNION ALL
    SELECT
        207, 32, '白蜡木边几', '体积灵活，适合沙发边、卧室角落与阅读区搭配使用。', 2,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1493663284031-b7e3aefcae8e?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>框架拼接稳固，支持尺寸细调，适合不同户型空间。</p><h3>材质说明</h3><p>白蜡木板材搭配开放式涂装，保留自然木纹呼吸感。</p><h3>适用场景</h3><p>客厅边几、床边置物与民宿软装都很合适。</p>',
        JSON_ARRAY('白蜡木', '开放式木器涂装'),
        '北欧木作',
        JSON_ARRAY('支持个性定制', '匠人定制'),
        1680.00,
        1,
        6,
        0
    UNION ALL
    SELECT
        207, 32, '原木小圆凳', '小巧实用，可作换鞋凳、花架或阅读角临时坐具。', 1,
        JSON_ARRAY(
            'https://images.unsplash.com/photo-1517705008128-361805f42e86?auto=format&fit=crop&w=1200&q=80',
            'https://images.unsplash.com/photo-1519710164239-da123dc03ef4?auto=format&fit=crop&w=1200&q=80'
        ),
        '<h3>工艺说明</h3><p>整体多轮打磨，边角圆润，表面使用环保涂层耐看耐用。</p><h3>材质说明</h3><p>榉木主材配合低气味保护漆，触感细腻安心。</p><h3>适用场景</h3><p>玄关、阳台角落与儿童阅读空间都能轻松使用。</p>',
        JSON_ARRAY('榉木', '环保涂层'),
        '温润木感',
        JSON_ARRAY('纯手工打造', '东方禅意'),
        398.00,
        1,
        14,
        0
) AS seed_products
WHERE NOT EXISTS (
    SELECT 1
    FROM product existing_product
    WHERE existing_product.name = seed_products.name
      AND existing_product.is_deleted = 0
);
