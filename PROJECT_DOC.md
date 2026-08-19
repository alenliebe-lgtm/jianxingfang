# 匠心坊 — 手工艺品定制平台 · 项目说明文档

## 1. 项目概述

"匠心坊"是一个连接消费者与手工艺人的在线定制电商平台,让消费者可以购买匠人的手工商品、提交个性化定制需求并获得匠人提交的定制方案,匠人则可以上架商品、接单制作。平台采用经典的**前后端分离**架构:前端是 **Vue 3 + Vite** 单页应用(SPA,客户端渲染),通过 RESTful API 与后端通信;后端是 **Spring Boot 3 + Spring Security + Spring Data JPA** 的 REST 服务,数据库为 **MySQL 8**,部署采用 **Docker Compose**(MySQL + 后端容器),前端静态资源由 **Nginx** 托管并反代后端 API。鉴权采用无状态的 **JWT**,聊天图片采用**本地磁盘存储 + Nginx 静态托管**。

---

## 2. 核心功能清单

- [用户登录] 消费者/匠人通过用户名密码登录前台,校验密码与 JWT 发放
- [管理员登录] 管理员通过独立接口登录后台,角色校验
- [消费者注册] 新用户以消费者身份注册,用户名/手机号唯一性校验
- [匠人注册申请] 以匠人身份注册,提交技能/作品集/简介,进入待审核状态
- [消费者申请成为匠人] 已登录消费者可申请升级为匠人,提交资质后待审核
- [商品浏览] 消费者/游客按分类、关键词、价格区间筛选并分页浏览商品
- [商品详情] 查看单件商品的多图、描述、价格、匠人信息
- [商品上架] 匠人创建并上架新商品
- [购物车管理] 向购物车添加商品、修改数量、删除商品
- [寻匠匹配] 根据需求描述,按关键词命中(技能/简介/商品)加权打分,匹配推荐匠人
- [提交定制需求] 消费者(含游客)提交定制需求,系统自动匹配并分配匠人
- [定制方案提交] 匠人对已分配的需求提交定制方案(标题/描述/价格/工期)
- [定制方案接受/拒绝] 消费者审阅匠人方案,选择接受或拒绝
- [即时通讯(全局会话)] 买家与匠人围绕需求进行文本/图片消息沟通,支持全局会话列表、未读红点、消息预览
- [图片上传] 聊天图片经 multipart 上传存本地磁盘,返回可访问 URL
- [电商下单] 购物车结算时填写收货信息(收货人/电话/地址/备注),按匠人拆分为多笔子订单
- [订单支付] 模拟支付(微信/支付宝),订单状态流转
- [订单发货] 匠人发货时手填物流公司与物流单号
- [确认收货] 消费者确认收货,订单完成
- [订单评价] 消费者对已完成订单进行评分与文字评价
- [定制订单全生命周期] 定制订单的沟通记录、生产日志、物流、质检、签收、售后等状态流转
- [社区动态] 匠人发布/编辑/删除社区帖子,所有人可浏览
- [热门匠人] 展示平台热门匠人榜单
- [管理员后台] 平台统计数据、用户管理、商品审核、订单退款、匠人审核
- [JWT 鉴权] 全接口 JWT 认证,过滤器解析 Token 并注入 SecurityContext
- [生产部署] Docker Compose 编排、Nginx 反代、MySQL 备份 cron、Let's Encrypt 证书续期

---

## 3. 逐项功能实现说明

### 功能:用户登录

- **实现思路**:前端 `LoginScreen.vue` 收集用户名密码,根据用户名是否含 `admin` 走不同登录接口。后端 `AuthService.login` 先通过 Spring Security 的 `AuthenticationManager` 认证用户名密码(密码用 BCrypt 比对),认证失败抛"用户名或密码错误";成功后查询用户实体,校验非管理员、匠人审核状态,最后用 `JwtTokenProvider` 生成含 `userId/role` 的 JWT 返回。前端收到 token 写入 `sessionStorage`,并通过 `emit('login')` 通知 `App.vue` 切换视图。
- **涉及文件**:`components/LoginScreen.vue`、`services/apiService.js`(login)、`backend/.../controller/AuthController.java`、`backend/.../service/AuthService.java`、`backend/.../security/JwtTokenProvider.java`
- **核心代码**:
```java
// AuthService.login — 认证 + 生成 JWT
authenticationManager.authenticate(
        new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
User user = userRepository.findByUsername(request.getUsername())
        .orElseThrow(() -> new RuntimeException("用户不存在"));
if (user.isAdmin()) throw new RuntimeException("请使用管理后台登录");
String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRoleName());
```
```js
// apiService.login — 存 token 到 sessionStorage
if (res.code === 200 && res.data) {
    setToken(res.data.token);          // sessionStorage.setItem('auth_token', token)
    return res.data;
}
```

---

### 功能:管理员登录

- **实现思路**:独立接口 `/api/admin/auth/login`,流程同用户登录但校验必须是管理员角色,否则拒绝。
- **涉及文件**:`components/LoginScreen.vue`(adminLogin)、`backend/.../controller/AuthController.java`、`backend/.../service/AuthService.java`(adminLogin)
- **核心代码**:
```java
if (!user.isAdmin()) throw new RuntimeException("非管理员账号");
String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRoleName());
```

---

### 功能:消费者注册

- **实现思路**:前端校验用户名/手机号/密码,调用 `/api/auth/register`。后端校验用户名和手机号唯一性(BCrypt 加密密码),创建 `ROLE_CONSUMER` 用户。
- **涉及文件**:`components/LoginScreen.vue`、`services/apiService.js`(register)、`backend/.../controller/AuthController.java`、`backend/.../service/AuthService.java`(registerConsumer)
- **核心代码**:
```java
if (userRepository.existsByUsername(request.getUsername())) throw new RuntimeException("用户名已存在");
User user = User.builder()
        .username(request.getUsername())
        .password(passwordEncoder.encode(request.getPassword()))
        .mobile(request.getMobile()).role(User.ROLE_CONSUMER).status(User.STATUS_ENABLED)
        .avatar("https://ui-avatars.com/api/?name=" + request.getUsername() + "&background=random")
        .build();
```

---

### 功能:匠人注册申请

- **实现思路**:注册时提交技能/作品集/简介,创建 `ROLE_ARTISAN` 但 `status=DISABLED`、`verifyStatus=VERIFY_PENDING`,需管理员审核通过后才能登录。
- **涉及文件**:`components/LoginScreen.vue`(registerArtisan)、`backend/.../service/AuthService.java`(registerArtisan)
- **核心代码**:
```java
User user = User.builder().role(User.ROLE_ARTISAN).status(User.STATUS_DISABLED)
        .verifyStatus(User.VERIFY_PENDING)
        .skills(request.getSkills()).portfolio(request.getPortfolio()).bio(request.getBio()).build();
```

---

### 功能:消费者申请成为匠人

- **实现思路**:已登录消费者调 `/api/user/apply-artisan`,后端将其角色改为匠人并置为待审核/禁用。
- **涉及文件**:`backend/.../controller/AuthController.java`、`backend/.../service/AuthService.java`(applyForArtisan)
- **核心代码**:
```java
user.setRole(User.ROLE_ARTISAN);
user.setVerifyStatus(User.VERIFY_PENDING);
user.setStatus(User.STATUS_DISABLED);
```

---

### 功能:商品浏览

- **实现思路**:前端 `Marketplace.vue` 调 `/api/products` 支持分类、关键词、价格区间、分页、排序。后端 `ProductService.getProducts` 用 JPA 动态条件查询。
- **涉及文件**:`components/Marketplace.vue`、`services/apiService.js`(getProducts)、`backend/.../controller/ProductController.java`、`backend/.../service/ProductService.java`
- **核心代码**:
```java
@GetMapping
public ApiResponse<Page<ProductDTO>> getProducts(@RequestParam(required = false) Long category,
        @RequestParam(required = false) String search, ...) {
    Page<ProductDTO> products = productService.getProducts(category, search, minPrice, maxPrice, page, size);
    return ApiResponse.success(products);
}
```

---

### 功能:商品详情

- **实现思路**:前端 `ProductDetail.vue` 展示多图切换、放大、价格、匠人信息,提供"加入购物车""定制相似""查看匠人"入口。
- **涉及文件**:`components/ProductDetail.vue`、`services/apiService.js`(getProductById)
- **核心代码**:
```js
const activeImage = ref(props.product.images[0])
const isZoomed = ref(false)   // 点击切换全屏放大
```

---

### 功能:商品上架

- **实现思路**:匠人调 `POST /api/products`,后端校验身份后创建商品。
- **涉及文件**:`backend/.../controller/ProductController.java`、`backend/.../service/ProductService.java`、`backend/.../dto/product/CreateProductRequest.java`

---

### 功能:购物车管理

- **实现思路**:前端 `CartView.vue` 调 `/api/cart` 系列接口完成增/改/删,购物车数量显示在导航栏红点上。
- **涉及文件**:`components/CartView.vue`、`services/apiService.js`(getCart/addToCart/updateCartItem/removeFromCart)、`backend/.../controller/CartController.java`、`backend/.../service/CartService.java`

---

### 功能:寻匠匹配

- **实现思路**:`ArtisanMatchService.matchArtisans` 基于关键词命中加权打分:技能命中 +30、简介命中 +20、商品标题命中 +15/件、商品数量 +5、销量 +1,按总分排序返回 Top 匹配。提交定制需求时内部调用此服务自动分配匠人。
- **涉及文件**:`backend/.../service/ArtisanMatchService.java`、`backend/.../controller/ArtisanMatchController.java`、`components/ArtisanMatchCard.vue`、`services/apiService.js`(matchArtisan)
- **核心代码**:
```java
// 技能库匹配 +30、简介匹配 +20、商品标题命中 +15/件
if (isContains(skills, reqRaw)) { scoreScore += 30; keywordHitCount++; }
if (isContains(bio, reqRaw)) { scoreScore += 20; keywordHitCount++; }
long productHits = products.stream().filter(p -> isContains(p.getName().toLowerCase(), reqRaw)).count();
scoreScore += productHits * 15;
```

---

### 功能:提交定制需求

- **实现思路**:前端 `CustomRequestModal.vue` 收集描述/预算/截止日/参考图,调 `POST /api/custom/requests`(游客走 `/visitor`)。后端创建需求时自动调 `ArtisanMatchService` 匹配并 `setAssignedArtisanId`。
- **涉及文件**:`components/CustomRequestModal.vue`、`services/apiService.js`(submitCustomRequest/submitVisitorRequest)、`backend/.../controller/CustomController.java`、`backend/.../service/CustomService.java`(submitRequest)
- **核心代码**:
```java
ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement.getDescription());
if (result.getMatches() != null && !result.getMatches().isEmpty()) {
    matchedArtisanId = candidateIds.stream()
            .min(Comparator.comparingLong(id -> requirementRepository.countByAssignedArtisanId(id)))
            .orElse(candidateIds.get(0));   // 选当前订单最少的匠人
    requirement.setAssignedArtisanId(matchedArtisanId);
}
```

---

### 功能:定制方案提交

- **实现思路**:匠人在聊天窗口 `ChatWindow.vue` 调起方案表单,调 `POST /api/custom/requests/{id}/proposals` 提交。
- **涉及文件**:`components/ChatWindow.vue`(handleSendProposal)、`backend/.../controller/CustomController.java`、`backend/.../service/CustomService.java`(createProposal)

---

### 功能:定制方案接受/拒绝

- **实现思路**:`PUT /api/custom/proposals/{id}/accept`(消费者)或 `reject`,后端流转需求状态。
- **涉及文件**:`components/ChatWindow.vue`(handleProposalAction)、`backend/.../controller/CustomController.java`

---

### 功能:即时通讯(全局会话)

- **实现思路**:这是本次重构的核心。旧版消息强绑 `requirement_id`,新版引入 `conversation` 表,会话以 `(consumer_id, artisan_id)` 为主维度、`requirement_id` 为可选上下文。`ConversationService.getOrCreateConversation` 通过唯一键 `(consumer_id, artisan_id, requirement_id)` upsert 会话;`listMyConversations` 按最后消息时间倒序返回会话列表,附带对方昵称/头像、未读数、最后消息预览。前端 `App.vue` 的"消息"导航直接进全局会话列表(不再依赖 `activeRequestId`),左侧列表显示预览/时间/未读红点,30 秒轮询刷新未读总数;`ChatWindow.vue` 改以 `conversationId` 为 props,调 `/api/chat/conversations/{id}/messages` 首屏拉最近 50 条、轮询时用 `afterId` 增量拉取,发消息走 `sendConversationMessage`,进入会话即 `markConversationRead`。
- **涉及文件**:`components/ChatWindow.vue`、`components/App.vue`(消息入口)、`services/apiService.js`(getConversations/getUnreadTotal/getConversationMessages/sendConversationMessage/markConversationRead/getOrCreateConversation)、`backend/.../controller/ChatController.java`、`backend/.../service/ConversationService.java`、`backend/.../service/ChatService.java`、`backend/.../repository/ConversationRepository.java`、`backend/.../entity/Conversation.java`、`db_schema.sql`(conversation 表)
- **核心代码**:
```java
// ConversationService.getOrCreateConversation — 唯一键 upsert
Conversation existing = conversationRepository.findExact(consumerId, artisanId, requirementId);
if (existing != null) return existing;
return conversationRepository.save(Conversation.builder()
        .consumerId(consumerId).artisanId(artisanId).requirementId(requirementId).build());

// App.vue — 进入会话即标记已读 + 本地立即清零红点
const openConversation = (conversationId) => {
  activeConversationId.value = conversationId
  if (conversationId) {
    markConversationRead(conversationId).then(() => {
      fetchUnreadTotal()
      const c = conversations.value.find(item => item.id === conversationId)
      if (c) c.unreadCount = 0
    })
  }
}

// ChatWindow — 增量轮询
const afterId = (!scrollToBottom && lastMessageId) ? lastMessageId : null
const data = await getConversationMessages(conversationId, afterId)
if (afterId && data.length > 0) {
  messages.value = [...messages.value, ...data]   // 增量 append
} else {
  messages.value = data                          // 首屏全量
}
```

---

### 功能:图片上传

- **实现思路**:前端 `apiService.uploadImage` 用 `FormData` 走 `POST /api/upload/image`(不经过通用 `request`,因为要传 `multipart/form-data` 不能设 `Content-Type`)。后端 `UploadService` 校验扩展名与大小(≤5MB),按 `yyyy/MM` 分子目录、UUID 命名存本地磁盘,返回 `/uploads/2026/07/xxx.jpg`。`WebMvcConfig` 把 `/uploads/**` 映射到磁盘绝对路径,Nginx 生产环境直接 alias 托管。
- **涉及文件**:`services/apiService.js`(uploadImage)、`backend/.../controller/UploadController.java`、`backend/.../service/UploadService.java`、`backend/.../config/WebMvcConfig.java`、`backend/.../config/SecurityConfig.java`(放行 /uploads)、`nginx/craftsman.conf`、`docker-compose.yml`(挂载 uploads 卷)
- **核心代码**:
```java
// UploadService.uploadImage
String monthDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
Path dirPath = uploadPath.resolve(monthDir);       // 绝对路径,避免 Tomcat 工作目录解析
Files.createDirectories(dirPath);
String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
Path target = dirPath.resolve(fileName);
try (java.io.InputStream in = file.getInputStream()) {
    Files.copy(in, target);                        // 用 Files.copy 替代 transferTo
}
return urlPrefix + "/" + monthDir + "/" + fileName;  // 如 /uploads/2026/07/xxx.jpg
```
```java
// WebMvcConfig — 静态资源映射到本地磁盘
String location = java.nio.file.Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
registry.addResourceHandler(urlPrefix + "/**").addResourceLocations(location);
```

---

### 功能:电商下单

- **实现思路**:前端 `CartView.vue` 点"去结算"切出收货信息表单(姓名/电话/地址/备注),校验电话 11 位后调 `POST /api/orders`。后端 `OrderService.createOrder` 按 `artisanId` 分组拆单(同一匠人的商品合并为一笔子单),每笔子单写入收货信息;下单后清空购物车。
- **涉及文件**:`components/CartView.vue`、`services/apiService.js`(createOrder)、`backend/.../controller/OrderController.java`、`backend/.../service/OrderService.java`(createOrder)、`backend/.../dto/order/CreateOrderRequest.java`
- **核心代码**:
```java
// 按 artisanId 分组拆单
Map<Long, List<PreparedCartItem>> groupedItems = new LinkedHashMap<>();
for (CartItem cartItem : cartItems) {
    groupedItems.computeIfAbsent(product.getArtisanId(), ignored -> new ArrayList<>())
            .add(new PreparedCartItem(product, cartItem.getQuantity(), image));
}
// 每笔子单写入收货信息
Order order = Order.builder().orderNo(generateOrderNo()).userId(userId)
        .totalAmount(totalAmount).status(Order.STATUS_PENDING_PAYMENT)
        .receiverName(req.getReceiverName()).receiverPhone(req.getReceiverPhone())
        .shippingAddress(req.getShippingAddress()).remark(req.getRemark()).build();
```

---

### 功能:订单支付

- **实现思路**:前端 `PaymentModal.vue` 提供微信/支付宝选择 + 3 秒倒计时模拟扫码,完成后调 `PUT /api/orders/{id}/pay`。后端改状态 `PENDING_PAYMENT → PAID`,记录支付方式与时间。
- **涉及文件**:`components/PaymentModal.vue`、`components/OrderList.vue`(handlePayConfirm)、`backend/.../service/OrderService.java`(payOrder)
- **核心代码**:
```java
if (!Order.STATUS_PENDING_PAYMENT.equals(order.getStatus()))
    throw new RuntimeException("Order is not in pending payment status");
order.setStatus(Order.STATUS_PAID);
order.setPaymentMethod(paymentMethod);
order.setPaymentTime(LocalDateTime.now());
```

---

### 功能:订单发货

- **实现思路**:前端 `OrderList.vue` 匠人点"立即发货"弹物流表单(物流公司+单号),调 `PUT /api/orders/{id}/ship`。后端校验订单为 `PAID` 且当前匠人是订单归属匠人,写入物流信息并改状态为 `SHIPPED`(不再写死"SF Express")。
- **涉及文件**:`components/OrderList.vue`(handleShip/submitShipping)、`services/apiService.js`(shipOrder)、`backend/.../service/OrderService.java`(shipOrder)、`backend/.../dto/order/ShipOrderRequest.java`
- **核心代码**:
```java
// shipOrder — 入参校验 + 手填物流
if (logisticsCompany == null || logisticsCompany.isBlank()) throw new RuntimeException("物流公司不能为空");
order.setStatus(Order.STATUS_SHIPPED);
order.setLogisticsCompany(logisticsCompany.trim());
order.setTrackingNo(trackingNo.trim());         // 匠人手填,不再自动生成
```

---

### 功能:确认收货

- **实现思路**:消费者调 `PUT /api/orders/{id}/confirm`,后端校验 `SHIPPED` 状态与用户归属,改 `COMPLETED`。
- **涉及文件**:`components/OrderList.vue`(handleConfirm)、`backend/.../service/OrderService.java`(confirmOrder)

---

### 功能:订单评价

- **实现思路**:消费者调 `PUT /api/orders/{id}/review` 提交 rating(1-5) 与 content,后端校验 `COMPLETED` 状态且未评价过,写入评价。
- **涉及文件**:`components/OrderList.vue`、`backend/.../service/OrderService.java`(reviewOrder)

---

### 功能:定制订单全生命周期

- **实现思路**:`CustomOrderService` 管理定制订单的沟通记录(communications)、生产日志(productions)、物流(logistics)、质检(qc-required/qc-pass)、签收(delivered)、售后(after-sale)、完成(complete)等状态,通过 `CustomOrderController` 暴露 REST 接口。
- **涉及文件**:`backend/.../controller/CustomOrderController.java`、`backend/.../service/CustomOrderService.java`、`backend/.../entity/CustomOrder.java`、`backend/.../entity/CustomCommunicationLog.java`、`backend/.../entity/CustomProductionLog.java`、`backend/.../entity/CustomLogistics.java`、`components/ArtisanDashboard.vue`(匠人侧操作)

---

### 功能:社区动态

- **实现思路**:匠人调 `POST /api/posts` 发帖,所有人可 `GET /api/posts` 浏览,作者可编辑/删除。
- **涉及文件**:`backend/.../controller/CommunityPostController.java`、`backend/.../service/CommunityPostService.java`、`backend/.../entity/CommunityPost.java`

---

### 功能:热门匠人

- **实现思路**:`GET /api/users/artisans/popular` 查匠人并按销量排序,返回 Top 10。前端 `Marketplace.vue` 展示。
- **涉及文件**:`components/Marketplace.vue`、`services/apiService.js`(getPopularArtisans)、`backend/.../controller/UserController.java`

---

### 功能:管理员后台

- **实现思路**:`AdminController` 提供平台统计(`/stats`)、用户列表/状态管理、商品审核、订单退款、匠人审核等接口,全部限 `ADMIN` 角色。前端 `AdminDashboard.vue` 渲染。
- **涉及文件**:`components/AdminDashboard.vue`、`backend/.../controller/AdminController.java`、`backend/.../controller/AdminAuthController.java`、`backend/.../service/AdminService.java`

---

### 功能:JWT 鉴权

- **实现思路**:`JwtAuthFilter`(OncePerRequestFilter)拦截每个请求,从 `Authorization: Bearer xxx` 提取 token,调 `JwtTokenProvider.validateToken` 校验签名与过期,通过后加载 `UserDetails` 构造 `UsernamePasswordAuthenticationToken` 注入 `SecurityContext`。`SecurityConfig` 配置 URL 放行规则(认证/上传等公开,其余需认证)与无状态会话。
- **涉及文件**:`backend/.../security/JwtAuthFilter.java`、`backend/.../security/JwtTokenProvider.java`、`backend/.../security/UserDetailsServiceImpl.java`、`backend/.../config/SecurityConfig.java`
- **核心代码**:
```java
// JwtAuthFilter.doFilterInternal
String token = getTokenFromRequest(request);   // Authorization 头去 Bearer 前缀
if (StringUtils.hasText(token) && jwtTokenProvider.validateToken(token)) {
    String username = jwtTokenProvider.extractUsername(token);
    UserDetails userDetails = userDetailsService.loadUserByUsername(username);
    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
            userDetails, null, userDetails.getAuthorities());
    SecurityContextHolder.getContext().setAuthentication(authentication);
}
filterChain.doFilter(request, response);
```

---

### 功能:生产部署

- **实现思路**:`docker-compose.yml` 编排 MySQL + backend 两服务,后端多阶段 Dockerfile(Maven 构建 → JRE 运行,非 root)。`nginx/craftsman.conf` HTTPS + 同源托管 dist + 反代 `/api/` + 托管 `/uploads/`。`scripts/deploy.sh` 一键部署(自动生成 .env、构建、起容器、装 Nginx)。`scripts/backup-mysql.sh` + `scripts/renew-ssl.sh` 配合 cron 做每日备份与证书续期。`db_migrations/` 目录提供生产库 schema 迁移 SQL。
- **涉及文件**:`docker-compose.yml`、`backend/Dockerfile`、`backend/.dockerignore`、`nginx/craftsman.conf`、`scripts/deploy.sh`、`scripts/backup-mysql.sh`、`scripts/renew-ssl.sh`、`db_migrations/20260718_add_conversation.sql`、`db_migrations/20260718_add_order_shipping.sql`
- **核心代码**:
```yaml
# docker-compose.yml backend 服务
backend:
  build: { context: ./backend }
  depends_on: { mysql: { condition: service_healthy } }
  environment:
    SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-prod}
    UPLOAD_DIR: /opt/craftsman/uploads
  ports: ["127.0.0.1:8080:8080"]
  volumes: [./uploads:/opt/craftsman/uploads]   # 宿主机与容器共享上传目录
```
```dockerfile
# Dockerfile — 多阶段构建
FROM maven:3.9-eclipse-temurin-17 AS builder
RUN mvn -B -q clean package -Pprod -DskipTests
FROM eclipse-temurin:17-jre-jammy
COPY --from=builder /build/target/craftsman-backend-*.jar /app/app.jar
USER craftsman                              # 非 root 运行
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
```