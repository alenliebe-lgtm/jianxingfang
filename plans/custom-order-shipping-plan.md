# 匠人定制订单发货与阶段跟踪方案

## 目标
1. 允许匠人对定制订单执行“标记发货”，并录入物流公司、快递单号。
2. 让买家可以实时查看定制订单所处阶段（沟通中 / 制作中 / 已发货 / 已完成）及物流信息。
3. 在店铺订单管理页（OrderList.vue）中显示待发货订单，覆盖商城订单与定制订单，避免截图中的“待发货为空”问题。

## 现状评估
- **数据模型**：CustomRequirement 仅保存 status，缺少物流字段；db_schema.sql 里虽然定义了 custom_order、custom_logistics 等表，但后端并未实现。
- **后端接口**：CustomService 目前只在 /api/custom/requests/{id}/status 中简单更新 status，未校验角色，也没写入物流信息或阶段日志。
- **前端**：App.vue 的定制视图已经有阶段进度条与 handleAdvanceStage，但点击“标记发货”只是直接调 updateCustomRequestStatus，没有采集快递信息。OrderList.vue 则只消费 /api/orders 返回的商城订单，导致匠人侧的「待发货」仅统计普通订单。定制需求即便处于 producing 也不会出现在此列表中，遂出现截图所示的空列表。

## 方案概览
1. **引入定制订单实体**：沿用 db_schema.sql 的 custom_order 表结构，新增 CustomOrder、CustomLogistics 实体与仓库，统一承载阶段、签署、物流等数据。CustomRequirement 继续承载需求本身。
2. **阶段状态机**：保留四个主阶段，落库在 custom_order.stage，并用 custom_order_flow 记录操作日志。状态流转规则：COMMUNICATING -> PRODUCING -> SHIPPED -> COMPLETED，每一步检查操作者角色以及必要字段。
3. **发货接口**：新增 PUT /api/custom/orders/{id}/ship，由匠人调用，强制填写 logisticsCompany、	rackingNo，更新 custom_order.stage = SHIPPED，写入 custom_logistics，同时同步 CustomRequirement.status = SHIPPED 以兼容旧视图。
4. **阶段推进接口**：
   - PUT /api/custom/orders/{id}/stage：支持从 COMMUNICATING 进入 PRODUCING（需有已接受方案），以及从 SHIPPED 进入 COMPLETED（买家确认）。
   - PUT /api/custom/orders/{id}/logistics：允许补录、更新物流轨迹。
5. **前端改造**：
   - 在 App.vue 的 handleAdvanceStage 中区分阶段：
     - communicating -> producing: 沿用原逻辑。
     - producing -> shipped: 打开一个 ShipCustomOrderModal，录入物流信息后调用新的 ship API。
     - shipped -> completed: 买家视角提供“确认收货”按钮。
   - 将 OrderList.vue 增加一个 tab 选项 custom_pending_ship，调用新接口 /api/custom/orders?stage=PRODUCING 并在匠人身份下混排到「待发货」统计中；或在加载订单时追加一次 custom order 请求合并成统一列表。
6. **店铺订单空列表原因及修复**：目前 OrderList.vue 只展示商城订单的 status === 'paid'，而匠人主要处理的是定制单，故“待发货”永远为空。合并 custom order 之后，pendingShipOrders 和 ilterTabs 统计将包含 custom_order.stage === PRODUCING 的记录，页面就能展示待发货条目。

## 数据结构变更
- CustomOrder 实体字段：id, requirementId, proposalId, buyerId, artisanId, stage, subStatus, shippedAt, deliveredAt, completedAt, confirmation/签署字段。
- CustomLogistics: orderId, company, trackingNo, latestStatus, latestTime, rawTrace。
- CustomRequirement: 补充 lastOrderId（方便回链）。
- Flyway/liquibase 或手写 SQL：执行 db_schema.sql 中相关建表语句，补充缺失字段。

## 后端实现步骤
1. **建模与仓库**
   - 新增 CustomOrder, CustomLogistics, CustomOrderFlow entity + repository。
   - 在 CustomService 中引入 CustomOrderService（新类）负责状态推进。
2. **创建订单**
   - 在 CustomService.acceptProposal 后创建 CustomOrder（stage=COMMUNICATING, buyer=userId, artisan=proposal.artisanId），并把 custom_requirement.status 置为 PRODUCING（现逻辑已做）。
3. **状态推进 API**
   - 新建 CustomOrderController：
     - GET /api/custom/orders：根据角色返回列表，支持 stage 过滤；artisan 视角用于订单页。
     - PUT /api/custom/orders/{id}/stage：泛化阶段流转校验。
     - PUT /api/custom/orders/{id}/ship：强制 logisticsCompany + trackingNo，写 CustomLogistics，更新 stage。
     - PUT /api/custom/orders/{id}/confirm：买家确认后 stage=COMPLETED。
4. **并发与权限**
   - 所有接口通过 @AuthenticationPrincipal 得到用户，校验 customOrder.artisanId 或 uyerId。
   - 发货接口只能从 PRODUCING 进入 SHIPPED。
5. **回写旧接口**
   - CustomService.getRequests 里的 mapStatus 改为优先读取 custom_order.stage，保持新旧数据一致。

## 前端改造步骤
1. **API 层 (services/apiService.js)**：
   - 新增 getCustomOrders, shipCustomOrder, confirmCustomOrder, updateCustomOrderStage, updateCustomOrderLogistics 方法，复用现有 updateCustomRequestStatus 作为兼容层。
2. **订单列表**
   - OrderList.vue 在 artisan 模式下 loadOrders 并行调用 /api/orders 与 /api/custom/orders?stage=PRODUCING|SHIPPED|COMPLETED，将 custom 数据映射成同样的渲染结构；status 分别映射为 paid/shipped/completed 以复用 UI。
   - 为 custom 订单提供 handleShipCustom，弹窗 ShipModal 收集物流信息。
3. **定制看板 (App.vue)**
   - handleAdvanceStage 根据当前阶段选择调用 updateCustomRequestStatus 或 shipCustomOrder/confirmCustomOrder。
   - stages 节点中新增 tooltip 展示物流信息（eq.logistics 数据通过新接口返回）。
4. **交互**
   - 在 ArtisanDashboard 的“待发货订单”卡片中使用新的 custom order 列表，显示 	rackingNo、收货人 等。

## 验收要点
- Artisan 登录后，在「瀹氬埗」页推进到“标记发货”时会弹出物流表单，提交后阶段变为“已发货”，并能在店铺订单的“待发货 / 待收货”标签中看到此订单。
- 客户登录后能看到同一 custom 订单，点击“确认收货”后阶段变为“已完成”。
- getOrders 接口仍仅负责商城订单，custom 订单通过新接口附加，保证双方数据隔离。

## 后续扩展
- 对接真实物流 API，定时回写 custom_logistics.raw_trace。
- 打通 custom_order_flow 以生成阶段时间线，前端可渲染为步骤条。
- 结合 custom_production_log 输出制作日记或 QC 报告。
