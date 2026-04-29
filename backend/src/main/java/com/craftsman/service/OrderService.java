package com.craftsman.service;

import com.craftsman.entity.CartItem;
import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.Product;
import com.craftsman.entity.User;
import com.craftsman.mq.OrderEventPublisher;
import com.craftsman.repository.CartItemRepository;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final OrderEventPublisher orderEventPublisher;
    private final AddressService addressService;

    @Transactional
    public List<OrderDTO> createOrder(Long userId, Long addressId, Long productId, Integer quantity) {
        return createOrder(userId, addressId, productId, quantity, "consumer");
    }

    @Transactional
    public List<OrderDTO> createOrder(Long userId, Long addressId, Long productId, Integer quantity, String role) {
        AddressService.AddressSnapshot address = addressService.requireAddressForOrder(userId, addressId);

        Map<Long, List<PreparedCartItem>> groupedItems = new LinkedHashMap<>();
        boolean fromCart = productId == null;

        if (fromCart) {
            List<CartItem> cartItems = cartItemRepository.findByUserId(userId);
            if (cartItems.isEmpty()) {
                throw new RuntimeException("Cart is empty");
            }

            for (CartItem cartItem : cartItems) {
                Product product = productRepository.findById(cartItem.getProductId())
                        .orElseThrow(() -> new RuntimeException("Product not found"));
                groupedItems.computeIfAbsent(product.getArtisanId(), ignored -> new ArrayList<>())
                        .add(new PreparedCartItem(product, cartItem.getQuantity(), extractPrimaryImage(product)));
            }

            cartItemRepository.deleteByUserId(userId);
        } else {
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));
            int safeQuantity = quantity == null || quantity <= 0 ? 1 : quantity;
            groupedItems.computeIfAbsent(product.getArtisanId(), ignored -> new ArrayList<>())
                    .add(new PreparedCartItem(product, safeQuantity, extractPrimaryImage(product)));
        }

        User buyer = userRepository.findById(userId).orElse(null);
        List<OrderDTO> createdOrders = new ArrayList<>();

        for (List<PreparedCartItem> artisanItems : groupedItems.values()) {
            BigDecimal totalAmount = artisanItems.stream()
                    .map(item -> item.product().getPriceMin().multiply(BigDecimal.valueOf(item.quantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Order order = Order.builder()
                    .orderNo(generateOrderNo())
                    .userId(userId)
                    .totalAmount(totalAmount)
                    .payAmount(totalAmount)
                    .status(Order.STATUS_PENDING_PAYMENT)
                    .receiverName(address.getReceiverName())
                    .receiverMobile(address.getMobile())
                    .receiverRegion(address.getRegion())
                    .receiverDetailAddress(address.getDetailAddress())
                    .receiverPostalCode(address.getPostalCode())
                    .build();
            order = orderRepository.save(order);

            final Long orderId = order.getId();
            List<OrderItem> orderItems = artisanItems.stream()
                    .map(item -> {
                        BigDecimal price = item.product().getPriceMin();
                        return OrderItem.builder()
                                .orderId(orderId)
                                .productId(item.product().getId())
                                .artisanId(item.product().getArtisanId())
                                .productName(item.product().getName())
                                .productImage(item.image())
                                .price(price)
                                .quantity(item.quantity())
                                .subtotal(price.multiply(BigDecimal.valueOf(item.quantity())))
                                .build();
                    })
                    .toList();

            orderItemRepository.saveAll(orderItems);
            orderEventPublisher.publishMallOrderEvent("ORDER_CREATED", order, userId, role);
            createdOrders.add(toOrderDTO(order, orderItems, buyer, artisanItems.isEmpty()
                    ? null
                    : userRepository.findById(artisanItems.get(0).product().getArtisanId()).orElse(null), userId));
        }

        return createdOrders;
    }

    private String extractPrimaryImage(Product product) {
        try {
            List<String> images = objectMapper.readValue(
                    product.getMainImages() != null ? product.getMainImages() : "[]",
                    new TypeReference<List<String>>() {
                    });
            return images.isEmpty() ? "" : images.get(0);
        } catch (Exception ignored) {
            return "";
        }
    }

    public PageResult<OrderDTO> getOrders(
            Long userId,
            String role,
            Integer page,
            Integer size,
            String status,
            String keyword,
            String startTime,
            String endTime) {

        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size <= 0 ? 10 : Math.min(size, 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        String dbStatus = normalizeStatusForDb(status);
        String trimmedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        LocalDateTime start = parseDateTime(startTime, false);
        LocalDateTime end = parseDateTime(endTime, true);

        Page<Order> orderPage;
        if ("admin".equals(role)) {
            orderPage = orderRepository.findAdminOrders(dbStatus, trimmedKeyword, start, end, pageable);
        } else if ("artisan".equals(role)) {
            // 匠人角色：同时查询作为消费者的购买记录和作为匠人的销售记录
            orderPage = findArtisanAllOrders(userId, dbStatus, trimmedKeyword, start, end, pageable);
        } else {
            orderPage = orderRepository.findConsumerOrders(userId, dbStatus, trimmedKeyword, start, end, pageable);
        }

        List<Order> orders = orderPage.getContent();
        if (orders.isEmpty()) {
            return PageResult.<OrderDTO>builder()
                    .content(List.of())
                    .page(safePage)
                    .size(safeSize)
                    .totalElements(orderPage.getTotalElements())
                    .totalPages(orderPage.getTotalPages())
                    .first(orderPage.isFirst())
                    .last(orderPage.isLast())
                    .build();
        }

        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        List<OrderItem> allItems = orderItemRepository.findByOrderIdIn(orderIds);
        Map<Long, List<OrderItem>> itemMap = allItems.stream().collect(Collectors.groupingBy(OrderItem::getOrderId));
        Map<Long, Product> productMap = productRepository.findAllById(
                allItems.stream().map(OrderItem::getProductId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Product::getId, product -> product));

        List<Long> buyerIds = orders.stream().map(Order::getUserId).distinct().toList();
        Map<Long, User> buyerMap = userRepository.findAllById(buyerIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        Map<Long, User> artisanMap = userRepository.findAllById(
                productMap.values().stream().map(Product::getArtisanId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, user -> user));

        List<OrderDTO> content = orders.stream()
                .map(order -> toOrderDTO(
                        order,
                        itemMap.getOrDefault(order.getId(), List.of()),
                        buyerMap.get(order.getUserId()),
                        resolveArtisan(itemMap.getOrDefault(order.getId(), List.of()), productMap, artisanMap), userId))
                .toList();

        return PageResult.<OrderDTO>builder()
                .content(content)
                .page(safePage)
                .size(safeSize)
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .first(orderPage.isFirst())
                .last(orderPage.isLast())
                .build();
    }

    @Transactional
    public void payOrder(Long orderId, Long userId, String role, String paymentMethod) {
        requireRole(role, "consumer", "artisan");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new RuntimeException("No permission to pay this order");
        }
        if (!Order.STATUS_PENDING_PAYMENT.equals(order.getStatus())) {
            throw new RuntimeException("Order is not in pending payment status");
        }

        order.setStatus(Order.STATUS_PAID);
        order.setPaymentMethod(normalizePaymentMethod(paymentMethod));
        order.setPaymentTime(LocalDateTime.now());
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_PAID", order, userId, role);
    }

    public PaymentSessionDTO preparePaymentSession(Long orderId, Long userId, String role, String paymentMethod) {
        requireRole(role, "consumer", "artisan");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new RuntimeException("No permission to pay this order");
        }
        if (!Order.STATUS_PENDING_PAYMENT.equals(order.getStatus())) {
            throw new RuntimeException("Order is not in pending payment status");
        }

        String normalizedMethod = normalizePaymentMethod(paymentMethod);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(15);

        return PaymentSessionDTO.builder()
                .orderId(order.getId().toString())
                .orderNo(order.getOrderNo())
                .paymentNo(buildPaymentNo(order, normalizedMethod, now))
                .paymentMethod(normalizedMethod)
                .paymentMethodLabel(resolvePaymentMethodLabel(normalizedMethod))
                .amount(order.getTotalAmount())
                .createdAt(toEpoch(now))
                .expiresAt(toEpoch(expiresAt))
                .expiresInSeconds(15 * 60)
                .qrCodeText(buildQrCodeText(order, normalizedMethod, expiresAt))
                .status("PENDING")
                .build();
    }

    @Transactional
    public void shipOrder(Long orderId, Long userId, String role) {
        shipOrder(orderId, userId, role, null, null);
    }

    @Transactional
    public void shipOrder(Long orderId, Long userId, String role, String logisticsCompany, String trackingNo) {
        requireRole(role, "artisan");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        // 增强验证：确保订单中的商品当前确实属于这个匠人
        // 防止用户在身份转换后试图发货其他匠人的商品
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
        for (OrderItem item : orderItems) {
            Product product = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));
            if (!product.getArtisanId().equals(userId)) {
                throw new RuntimeException("No permission to ship this order");
            }
        }

        // 原有的权限检查保持不变
        if (!orderRepository.existsByOrderIdAndArtisanId(orderId, userId)) {
            throw new RuntimeException("No permission to ship this order");
        }
        if (!Order.STATUS_PAID.equals(order.getStatus())) {
            throw new RuntimeException("Only paid orders can be shipped");
        }

        order.setStatus(Order.STATUS_SHIPPED);
        order.setLogisticsCompany(hasText(logisticsCompany) ? logisticsCompany.trim() : "SF Express");
        order.setTrackingNo(hasText(trackingNo) ? trackingNo.trim() : "SF" + System.currentTimeMillis());
        order.setShippedAt(LocalDateTime.now());
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_SHIPPED", order, userId, role);
    }

    public void confirmOrder(Long orderId, Long userId, String role) {
        requireRole(role, "consumer", "artisan");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!Order.STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("Order is not shipped yet");
        }

        order.setStatus(Order.STATUS_COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_COMPLETED", order, userId, role);
    }

    public void requestRefund(Long orderId, Long userId, String role) {
        requireRole(role, "consumer", "artisan");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("No permission to request refund for this order");
        }
        if (!Order.STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("Only shipped orders can be rejected for refund");
        }

        order.setStatus(Order.STATUS_REFUND_REQUESTED);
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_REFUND_REQUESTED", order, userId, role);
    }

    public void refundOrder(Long orderId, String role) {
        requireRole(role, "admin");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (Order.STATUS_REFUNDED.equals(order.getStatus())) {
            throw new RuntimeException("Order is already refunded");
        }
        if (!Order.STATUS_REFUND_REQUESTED.equals(order.getStatus())) {
            throw new RuntimeException("Only refund requested orders can be refunded");
        }

        order.setStatus(Order.STATUS_REFUNDED);
        order.setRefundedAt(LocalDateTime.now());
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_REFUNDED", order, null, role);
    }

    @Transactional
    public OrderDTO reviewOrder(Long orderId, Long userId, String role, Integer rating, String content) {
        requireRole(role, "consumer", "artisan");

        if (rating == null || rating < 1 || rating > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }

        String reviewContent = content == null ? "" : content.trim();
        if (reviewContent.isEmpty()) {
            throw new RuntimeException("Review content is required");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new RuntimeException("No permission to review this order");
        }
        if (!Order.STATUS_COMPLETED.equals(order.getStatus())) {
            throw new RuntimeException("Only completed orders can be reviewed");
        }
        if (order.getReviewRating() != null || order.getReviewedAt() != null) {
            throw new RuntimeException("Order has already been reviewed");
        }

        order.setReviewRating(rating);
        order.setReviewContent(reviewContent);
        order.setReviewedAt(LocalDateTime.now());
        orderRepository.save(order);
        orderEventPublisher.publishMallOrderEvent("ORDER_REVIEWED", order, userId, role);

        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
        User buyer = userRepository.findById(order.getUserId()).orElse(null);
        Map<Long, Product> productMap = productRepository.findAllById(
                items.stream().map(OrderItem::getProductId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Product::getId, product -> product));
        Map<Long, User> artisanMap = userRepository.findAllById(
                productMap.values().stream().map(Product::getArtisanId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        return toOrderDTO(order, items, buyer, resolveArtisan(items, productMap, artisanMap), userId);
    }

    private void requireRole(String actualRole, String... expectedRoles) {
        for (String expectedRole : expectedRoles) {
            if (expectedRole.equals(actualRole)) {
                return;
            }
        }
        throw new RuntimeException("No permission for this operation");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String normalizeStatusForDb(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return null;
        }
        return switch (status.toLowerCase()) {
            case "pending_payment" -> Order.STATUS_PENDING_PAYMENT;
            case "paid" -> Order.STATUS_PAID;
            case "shipped" -> Order.STATUS_SHIPPED;
            case "refund_requested" -> Order.STATUS_REFUND_REQUESTED;
            case "completed" -> Order.STATUS_COMPLETED;
            case "refunded" -> Order.STATUS_REFUNDED;
            default -> status.toUpperCase();
        };
    }

    private LocalDateTime parseDateTime(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
        }

        try {
            LocalDate date = LocalDate.parse(trimmed);
            return endOfDay ? LocalDateTime.of(date, LocalTime.MAX) : date.atStartOfDay();
        } catch (DateTimeParseException ignored) {
        }

        throw new RuntimeException("Invalid date format: " + value);
    }

    private String generateOrderNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = String.format("%04d", new Random().nextInt(10000));
        return "ORD" + timestamp + random;
    }

    private record PreparedCartItem(Product product, Integer quantity, String image) {
    }

    private OrderDTO toOrderDTO(Order order, List<OrderItem> items, User buyer, User artisan) {
        return toOrderDTO(order, items, buyer, artisan, null);
    }

    private OrderDTO toOrderDTO(Order order, List<OrderItem> items, User buyer, User artisan, Long currentUserId) {
        Map<Long, Product> itemProductMap = productRepository.findAllById(
                        items.stream().map(OrderItem::getProductId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Product::getId, product -> product));

        List<OrderDTO.OrderItemDTO> itemDTOs = items.stream()
                .map(item -> {
                    Product product = itemProductMap.get(item.getProductId());
                    return OrderDTO.OrderItemDTO.builder()
                            .productId(item.getProductId().toString())
                            .artisanId(product != null && product.getArtisanId() != null
                                    ? product.getArtisanId().toString()
                                    : null)
                            .name(item.getProductName())
                            .price(item.getPrice())
                            .quantity(item.getQuantity())
                            .image(item.getProductImage())
                            .build();
                })
                .toList();

        OrderDTO.LogisticsDTO logistics = null;
        if (order.getLogisticsCompany() != null) {
            List<Map<String, String>> history = new ArrayList<>();
            if (order.getPaymentTime() != null) {
                history.add(Map.of(
                        "time", formatTime(order.getPaymentTime(), true),
                        "status", "订单已支付，等待商家出库"));
            }
            if (order.getShippedAt() != null) {
                history.add(Map.of(
                        "time", formatTime(order.getShippedAt(), true),
                        "status", "包裹已出库，等待快递揽收"));
                history.add(Map.of(
                        "time", formatTime(order.getShippedAt().plusHours(6), true),
                        "status", "包裹运输中"));
            }
            if (order.getCompletedAt() != null) {
                history.add(Map.of(
                        "time", formatTime(order.getCompletedAt(), true),
                        "status", "买家已签收"));
            }
            if (history.isEmpty()) {
                history.add(Map.of(
                        "time", formatTime(order.getUpdatedAt(), true),
                        "status", "物流信息准备中"));
            }
            logistics = OrderDTO.LogisticsDTO.builder()
                    .company(order.getLogisticsCompany())
                    .trackingNo(order.getTrackingNo())
                    .history(history)
                    .build();
        }

        OrderDTO.ReviewDTO review = null;
        if (order.getReviewRating() != null) {
            review = OrderDTO.ReviewDTO.builder()
                    .rating(order.getReviewRating())
                    .content(order.getReviewContent())
                    .timestamp(toEpoch(order.getReviewedAt()))
                    .build();
        }

        List<OrderDTO.TimelineDTO> timeline = buildTimeline(order);

        OrderDTO.BuyerDTO buyerDTO = null;
        if (buyer != null) {
            String name = buyer.getNickname() != null && !buyer.getNickname().isBlank()
                    ? buyer.getNickname()
                    : buyer.getUsername();
            buyerDTO = OrderDTO.BuyerDTO.builder()
                    .id(buyer.getId().toString())
                    .name(name)
                    .mobileMasked(maskMobile(buyer.getMobile()))
                    .build();
        }

        OrderDTO.ArtisanDTO artisanDTO = null;
        if (artisan != null) {
            String name = artisan.getNickname() != null && !artisan.getNickname().isBlank()
                    ? artisan.getNickname()
                    : artisan.getUsername();
            artisanDTO = OrderDTO.ArtisanDTO.builder()
                    .id(artisan.getId().toString())
                    .name(name)
                    .build();
        }

        OrderDTO.ShippingAddressDTO shippingAddress = null;
        if (order.getReceiverName() != null || order.getReceiverDetailAddress() != null) {
            shippingAddress = OrderDTO.ShippingAddressDTO.builder()
                    .receiverName(order.getReceiverName())
                    .receiverMobile(maskMobile(order.getReceiverMobile()))
                    .region(order.getReceiverRegion())
                    .detailAddress(order.getReceiverDetailAddress())
                    .postalCode(order.getReceiverPostalCode())
                    .fullAddress(buildFullAddress(order.getReceiverRegion(), order.getReceiverDetailAddress()))
                    .build();
        }

        return OrderDTO.builder()
                .id(order.getId().toString())
                .orderNo(order.getOrderNo())
                .items(itemDTOs)
                .totalAmount(order.getTotalAmount())
                .status(mapStatus(order.getStatus()))
                .paymentMethod(order.getPaymentMethod())
                .createdAt(toEpoch(order.getCreatedAt()))
                .paymentTime(toEpoch(order.getPaymentTime()))
                .shippedAt(toEpoch(order.getShippedAt()))
                .completedAt(toEpoch(order.getCompletedAt()))
                .refundedAt(toEpoch(order.getRefundedAt()))
                .logistics(logistics)
                .review(review)
                .timeline(timeline)
                .buyer(buyerDTO)
                .artisan(artisanDTO)
                .shippingAddress(shippingAddress)
                .orderType(resolveOrderType(order, currentUserId)) // 添加订单类型
                .build();
    }

    private String buildFullAddress(String region, String detailAddress) {
        String safeRegion = region == null ? "" : region.trim();
        String safeDetail = detailAddress == null ? "" : detailAddress.trim();
        if (safeRegion.isEmpty()) {
            return safeDetail;
        }
        if (safeDetail.isEmpty()) {
            return safeRegion;
        }
        return safeRegion + " " + safeDetail;
    }

    /**
     * 解析订单类型：购买订单(purchase)或销售订单(sales)
     */
    private String resolveOrderType(Order order, Long currentUserId) {
        if (currentUserId == null) {
            return "unknown";
        }

        // 如果当前用户是订单的买家，则是购买订单
        if (currentUserId.equals(order.getUserId())) {
            return "purchase";
        }

        // 否则是销售订单（当前用户是卖家）
        return "sales";
    }

    private User resolveArtisan(List<OrderItem> items, Map<Long, Product> productMap, Map<Long, User> artisanMap) {
        List<Long> artisanIds = items.stream()
                .map(item -> productMap.get(item.getProductId()))
                .filter(product -> product != null && product.getArtisanId() != null)
                .map(Product::getArtisanId)
                .distinct()
                .toList();
        if (artisanIds.size() != 1) {
            return null;
        }
        return artisanMap.get(artisanIds.get(0));
    }

    private List<OrderDTO.TimelineDTO> buildTimeline(Order order) {
        List<OrderDTO.TimelineDTO> timeline = new ArrayList<>();
        if (order.getCreatedAt() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("created").label("Order created")
                    .timestamp(toEpoch(order.getCreatedAt())).build());
        }
        if (order.getPaymentTime() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("paid").label("Payment completed")
                    .timestamp(toEpoch(order.getPaymentTime())).build());
        }
        if (order.getShippedAt() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("shipped").label("Order shipped")
                    .timestamp(toEpoch(order.getShippedAt())).build());
        }
        if (order.getCompletedAt() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("completed").label("Order completed")
                    .timestamp(toEpoch(order.getCompletedAt())).build());
        }
        if (order.getRefundedAt() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("refunded").label("Order refunded")
                    .timestamp(toEpoch(order.getRefundedAt())).build());
        }
        if (order.getReviewedAt() != null) {
            timeline.add(OrderDTO.TimelineDTO.builder().key("reviewed").label("Review submitted")
                    .timestamp(toEpoch(order.getReviewedAt())).build());
        }
        timeline.sort(Comparator.comparingLong(OrderDTO.TimelineDTO::getTimestamp));
        return timeline;
    }

    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return mobile == null ? "" : mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }

    private String normalizePaymentMethod(String paymentMethod) {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            return "wechat";
        }
        String normalized = paymentMethod.trim().toLowerCase();
        return switch (normalized) {
            case "wechat", "alipay" -> normalized;
            default -> throw new RuntimeException("Unsupported payment method");
        };
    }

    private String resolvePaymentMethodLabel(String paymentMethod) {
        return switch (paymentMethod) {
            case "alipay" -> "支付宝";
            default -> "微信支付";
        };
    }

    private String buildPaymentNo(Order order, String paymentMethod, LocalDateTime now) {
        String suffix = DateTimeFormatter.ofPattern("MMddHHmmss").format(now);
        return "PAY-" + paymentMethod.toUpperCase() + "-" + order.getId() + "-" + suffix;
    }

    private String buildQrCodeText(Order order, String paymentMethod, LocalDateTime expiresAt) {
        return "craftsman://pay?orderNo=" + order.getOrderNo()
                + "&method=" + paymentMethod
                + "&amount=" + order.getTotalAmount()
                + "&expiresAt=" + expiresAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private Long toEpoch(LocalDateTime time) {
        return time != null
                ? time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : null;
    }

    private String formatTime(LocalDateTime time, boolean withSeconds) {
        if (time == null) {
            return "";
        }
        DateTimeFormatter formatter = withSeconds
                ? DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                : DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return time.format(formatter);
    }

    private String mapStatus(String status) {
        return switch (status) {
            case Order.STATUS_PENDING_PAYMENT -> "pending_payment";
            case Order.STATUS_PAID -> "paid";
            case Order.STATUS_SHIPPED -> "shipped";
            case Order.STATUS_REFUND_REQUESTED -> "refund_requested";
            case Order.STATUS_COMPLETED -> "completed";
            case Order.STATUS_REFUNDED -> "refunded";
            default -> status.toLowerCase();
        };
    }

    /**
     * 查询匠人所有相关订单（包括作为消费者的购买记录和作为匠人的销售记录）
     */
    private Page<Order> findArtisanAllOrders(
            Long userId,
            String status,
            String keyword,
            LocalDateTime startTime,
            LocalDateTime endTime,
            Pageable pageable) {

        // 获取作为消费者的订单（购买记录）
        Page<Order> consumerOrders = orderRepository.findConsumerOrders(
                userId, status, keyword, startTime, endTime,
                PageRequest.of(0, Integer.MAX_VALUE, pageable.getSort()));

        // 获取作为匠人的订单（销售记录）
        Page<Order> artisanOrders = orderRepository.findArtisanOrders(
                userId, status, keyword, startTime, endTime,
                PageRequest.of(0, Integer.MAX_VALUE, pageable.getSort()));

        // 合并两个订单列表，去重
        List<Order> allOrders = new ArrayList<>();
        Set<Long> orderIds = new HashSet<>();

        // 添加消费者订单（购买记录）
        for (Order order : consumerOrders.getContent()) {
            if (orderIds.add(order.getId())) {
                allOrders.add(order);
            }
        }

        // 添加工匠人订单（销售记录）
        for (Order order : artisanOrders.getContent()) {
            if (orderIds.add(order.getId())) {
                allOrders.add(order);
            }
        }

        // 按创建时间降序排序
        allOrders.sort((o1, o2) -> o2.getCreatedAt().compareTo(o1.getCreatedAt()));

        // 分页处理
        int totalElements = allOrders.size();
        int totalPages = (int) Math.ceil((double) totalElements / pageable.getPageSize());
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), totalElements);

        List<Order> pageContent = start < totalElements ? allOrders.subList(start, end) : List.of();

        // 创建简单的Page实现
        return new PageImpl<>(pageContent, pageable, totalElements);
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class PageResult<T> {
        private List<T> content;
        private Integer page;
        private Integer size;
        private Long totalElements;
        private Integer totalPages;
        private Boolean first;
        private Boolean last;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class PaymentSessionDTO {
        private String orderId;
        private String orderNo;
        private String paymentNo;
        private String paymentMethod;
        private String paymentMethodLabel;
        private BigDecimal amount;
        private Long createdAt;
        private Long expiresAt;
        private Integer expiresInSeconds;
        private String qrCodeText;
        private String status;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class OrderDTO {
        private String id;
        private String orderNo;
        private List<OrderItemDTO> items;
        private BigDecimal totalAmount;
        private String status;
        private String paymentMethod;
        private Long createdAt;
        private Long paymentTime;
        private Long shippedAt;
        private Long completedAt;
        private Long refundedAt;
        private LogisticsDTO logistics;
        private ReviewDTO review;
        private List<TimelineDTO> timeline;
        private BuyerDTO buyer;
        private ArtisanDTO artisan;
        private ShippingAddressDTO shippingAddress;
        private String orderType; // 订单类型：purchase(购买) 或 sales(销售)

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class OrderItemDTO {
            private String productId;
            private String artisanId;
            private String name;
            private BigDecimal price;
            private Integer quantity;
            private String image;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class LogisticsDTO {
            private String company;
            private String trackingNo;
            private List<Map<String, String>> history;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class ReviewDTO {
            private Integer rating;
            private String content;
            private Long timestamp;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class TimelineDTO {
            private String key;
            private String label;
            private Long timestamp;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class BuyerDTO {
            private String id;
            private String name;
            private String mobileMasked;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class ArtisanDTO {
            private String id;
            private String name;
        }

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class ShippingAddressDTO {
            private String receiverName;
            private String receiverMobile;
            private String region;
            private String detailAddress;
            private String postalCode;
            private String fullAddress;
        }
    }
}
