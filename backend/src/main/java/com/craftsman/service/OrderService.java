package com.craftsman.service;

import com.craftsman.entity.CartItem;
import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.Product;
import com.craftsman.entity.User;
import com.craftsman.dto.order.CreateOrderRequest;
import com.craftsman.repository.CartItemRepository;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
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

    @Transactional
    public List<OrderDTO> createOrder(Long userId, CreateOrderRequest req) {
        if (req == null) {
            throw new RuntimeException("收货信息不能为空");
        }
        List<CartItem> cartItems = cartItemRepository.findByUserId(userId);
        if (cartItems.isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }

        Map<Long, List<PreparedCartItem>> groupedItems = new LinkedHashMap<>();

        for (CartItem cartItem : cartItems) {
            Product product = productRepository.findById(cartItem.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            String image = "";
            try {
                List<String> images = objectMapper.readValue(
                        product.getMainImages() != null ? product.getMainImages() : "[]",
                        new TypeReference<List<String>>() {
                        });
                if (!images.isEmpty()) {
                    image = images.get(0);
                }
            } catch (Exception ignored) {
            }

            groupedItems.computeIfAbsent(product.getArtisanId(), ignored -> new ArrayList<>())
                    .add(new PreparedCartItem(product, cartItem.getQuantity(), image));
        }

        cartItemRepository.deleteByUserId(userId);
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
                    .status(Order.STATUS_PENDING_PAYMENT)
                    .receiverName(req.getReceiverName())
                    .receiverPhone(req.getReceiverPhone())
                    .shippingAddress(req.getShippingAddress())
                    .remark(req.getRemark())
                    .build();
            order = orderRepository.save(order);

            final Long orderId = order.getId();
            List<OrderItem> orderItems = artisanItems.stream()
                    .map(item -> OrderItem.builder()
                            .orderId(orderId)
                            .productId(item.product().getId())
                            .productName(item.product().getName())
                            .productImage(item.image())
                            .price(item.product().getPriceMin())
                            .quantity(item.quantity())
                            .build())
                    .toList();

            orderItemRepository.saveAll(orderItems);
            createdOrders.add(toOrderDTO(order, orderItems, buyer, artisanItems.isEmpty()
                    ? null
                    : userRepository.findById(artisanItems.get(0).product().getArtisanId()).orElse(null)));
        }

        return createdOrders;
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
            orderPage = orderRepository.findArtisanOrders(userId, dbStatus, trimmedKeyword, start, end, pageable);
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
                        resolveArtisan(itemMap.getOrDefault(order.getId(), List.of()), productMap, artisanMap)))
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
        requireRole(role, "consumer");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new RuntimeException("No permission to pay this order");
        }
        if (!Order.STATUS_PENDING_PAYMENT.equals(order.getStatus())) {
            throw new RuntimeException("Order is not in pending payment status");
        }

        order.setStatus(Order.STATUS_PAID);
        order.setPaymentMethod(paymentMethod);
        order.setPaymentTime(LocalDateTime.now());
        orderRepository.save(order);
    }

    @Transactional
    public void shipOrder(Long orderId, Long userId, String role, String logisticsCompany, String trackingNo) {
        requireRole(role, "artisan");

        if (logisticsCompany == null || logisticsCompany.isBlank()) {
            throw new RuntimeException("物流公司不能为空");
        }
        if (trackingNo == null || trackingNo.isBlank()) {
            throw new RuntimeException("物流单号不能为空");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByOrderIdAndArtisanId(orderId, userId)) {
            throw new RuntimeException("No permission to ship this order");
        }
        if (!Order.STATUS_PAID.equals(order.getStatus())) {
            throw new RuntimeException("Only paid orders can be shipped");
        }

        order.setStatus(Order.STATUS_SHIPPED);
        order.setLogisticsCompany(logisticsCompany.trim());
        order.setTrackingNo(trackingNo.trim());
        order.setShippedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

    @Transactional
    public void confirmOrder(Long orderId, Long userId, String role) {
        requireRole(role, "consumer");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new RuntimeException("No permission to confirm this order");
        }
        if (!Order.STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("Only shipped orders can be confirmed");
        }

        order.setStatus(Order.STATUS_COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

    @Transactional
    public void refundOrder(Long orderId, String role) {
        requireRole(role, "admin");

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (Order.STATUS_REFUNDED.equals(order.getStatus())) {
            throw new RuntimeException("Order is already refunded");
        }

        order.setStatus(Order.STATUS_REFUNDED);
        order.setRefundedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

    @Transactional
    public OrderDTO reviewOrder(Long orderId, Long userId, String role, Integer rating, String content) {
        requireRole(role, "consumer");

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
        return toOrderDTO(order, items, buyer, resolveArtisan(items, productMap, artisanMap));
    }

    private void requireRole(String actualRole, String expectedRole) {
        if (!expectedRole.equals(actualRole)) {
            throw new RuntimeException("No permission for this operation");
        }
    }

    private String normalizeStatusForDb(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return null;
        }
        return switch (status.toLowerCase()) {
            case "pending_payment" -> Order.STATUS_PENDING_PAYMENT;
            case "paid" -> Order.STATUS_PAID;
            case "shipped" -> Order.STATUS_SHIPPED;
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
        List<OrderDTO.OrderItemDTO> itemDTOs = items.stream()
                .map(item -> OrderDTO.OrderItemDTO.builder()
                        .productId(item.getProductId().toString())
                        .name(item.getProductName())
                        .price(item.getPrice())
                        .quantity(item.getQuantity())
                        .image(item.getProductImage())
                        .build())
                .toList();

        OrderDTO.LogisticsDTO logistics = null;
        if (order.getLogisticsCompany() != null) {
            String shippedTime = formatTime(order.getShippedAt(), true);
            String latestTime = shippedTime != null
                    ? shippedTime
                    : formatTime(order.getUpdatedAt(), true);
            logistics = OrderDTO.LogisticsDTO.builder()
                    .company(order.getLogisticsCompany())
                    .trackingNo(order.getTrackingNo())
                    .history(List.of(
                            Map.of("time", latestTime, "status", "picked up")))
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
                .receiverName(order.getReceiverName())
                .receiverPhone(maskMobile(order.getReceiverPhone()))
                .shippingAddress(order.getShippingAddress())
                .remark(order.getRemark())
                .build();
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
            case Order.STATUS_COMPLETED -> "completed";
            case Order.STATUS_REFUNDED -> "refunded";
            default -> status.toLowerCase();
        };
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
        private String receiverName;
        private String receiverPhone;
        private String shippingAddress;
        private String remark;

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class OrderItemDTO {
            private String productId;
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
    }
}
