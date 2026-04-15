package com.craftsman.config;

import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.CommunityPost;
import com.craftsman.entity.Product;
import com.craftsman.entity.ProductCategory;
import com.craftsman.entity.User;
import com.craftsman.entity.UserAddress;
import com.craftsman.repository.CommunityPostRepository;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductCategoryRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserAddressRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CommunityPostRepository communityPostRepository;
    private final UserAddressRepository userAddressRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        if (userRepository.count() == 0) {
            initUsers();
        }
        if (categoryRepository.count() == 0) {
            initCategories();
        }
        if (productRepository.count() == 0) {
            initProducts();
        }
        if (userAddressRepository.count() == 0) {
            initAddresses();
        }
        if (orderRepository.count() == 0) {
            initDemoOrders();
        }
        if (communityPostRepository.count() == 0) {
            initCommunityPosts();
        }
    }

    private void initAddresses() {
        User consumer = userRepository.findByUsername("consumer").orElse(null);
        if (consumer == null) {
            return;
        }

        userAddressRepository.save(UserAddress.builder()
                .userId(consumer.getId())
                .receiverName("张三")
                .mobile("13800000001")
                .region("上海市 浦东新区")
                .detailAddress("世纪大道 100 号 18 楼")
                .postalCode("200120")
                .label("家")
                .isDefault(1)
                .build());

        userAddressRepository.save(UserAddress.builder()
                .userId(consumer.getId())
                .receiverName("张三")
                .mobile("13800000001")
                .region("上海市 徐汇区")
                .detailAddress("漕溪北路 88 号 6 楼")
                .postalCode("200030")
                .label("公司")
                .isDefault(0)
                .build());

        log.info("Initialized user addresses");
    }

    private void initUsers() {
        userRepository.save(User.builder()
                .username("admin")
                .password(passwordEncoder.encode("admin123"))
                .nickname("管理员")
                .mobile("13800000000")
                .role(User.ROLE_ADMIN)
                .status(User.STATUS_ENABLED)
                .avatar("https://ui-avatars.com/api/?name=Admin&background=4F46E5&color=fff")
                .build());

        userRepository.save(User.builder()
                .username("consumer")
                .password(passwordEncoder.encode("123456"))
                .nickname("张三")
                .mobile("13800000001")
                .role(User.ROLE_CONSUMER)
                .status(User.STATUS_ENABLED)
                .avatar("https://ui-avatars.com/api/?name=User&background=10B981&color=fff")
                .build());

        userRepository.save(User.builder()
                .username("artisan1")
                .password(passwordEncoder.encode("123456"))
                .nickname("李师傅")
                .mobile("13800000002")
                .role(User.ROLE_ARTISAN)
                .status(User.STATUS_ENABLED)
                .avatar("https://ui-avatars.com/api/?name=Artisan1&background=F59E0B&color=fff")
                .build());

        userRepository.save(User.builder()
                .username("artisan2")
                .password(passwordEncoder.encode("123456"))
                .nickname("王匠人")
                .mobile("13800000003")
                .role(User.ROLE_ARTISAN)
                .status(User.STATUS_ENABLED)
                .avatar("https://ui-avatars.com/api/?name=Artisan2&background=EF4444&color=fff")
                .build());

        log.info("Initialized demo users");
    }

    private void initCategories() {
        List<String> categoryNames = List.of("陶瓷", "皮具", "木作", "首饰", "布艺", "金属");
        for (int i = 0; i < categoryNames.size(); i++) {
            categoryRepository.save(ProductCategory.builder()
                    .name(categoryNames.get(i))
                    .parentId(0L)
                    .level(1)
                    .sortOrder(i)
                    .build());
        }
        log.info("Initialized product categories");
    }

    private void initProducts() throws Exception {
        User artisan1 = userRepository.findByUsername("artisan1").orElse(null);
        User artisan2 = userRepository.findByUsername("artisan2").orElse(null);
        if (artisan1 == null || artisan2 == null) {
            return;
        }

        ProductCategory ceramicCategory = categoryRepository
                .findByParentIdAndIsDeletedOrderBySortOrderAsc(0L, 0)
                .stream().filter(c -> "陶瓷".equals(c.getName())).findFirst().orElse(null);
        ProductCategory leatherCategory = categoryRepository
                .findByParentIdAndIsDeletedOrderBySortOrderAsc(0L, 0)
                .stream().filter(c -> "皮具".equals(c.getName())).findFirst().orElse(null);
        if (ceramicCategory == null || leatherCategory == null) {
            return;
        }

        productRepository.save(Product.builder()
                .name("手工青花瓷茶具")
                .subTitle("传统工艺，匠心制作")
                .artisanId(artisan1.getId())
                .categoryId(ceramicCategory.getId())
                .type(1)
                .priceMin(new BigDecimal("599.00"))
                .mainImages(objectMapper.writeValueAsString(List.of(
                        "https://images.unsplash.com/photo-1578749556568-bc2c40e68b61?w=400")))
                .detailHtml("<p>精选上等瓷土，采用传统青花工艺烧制...</p>")
                .status(Product.STATUS_ON)
                .salesCount(156)
                .build());

        productRepository.save(Product.builder()
                .name("景德镇手绘花瓶")
                .subTitle("国风美学，收藏佳品")
                .artisanId(artisan1.getId())
                .categoryId(ceramicCategory.getId())
                .type(2)
                .priceMin(new BigDecimal("888.00"))
                .mainImages(objectMapper.writeValueAsString(List.of(
                        "https://images.unsplash.com/photo-1565193566173-7a0ee3dbe261?w=400")))
                .detailHtml("<p>景德镇名匠手绘，每一件都是独一无二的艺术品...</p>")
                .status(Product.STATUS_ON)
                .salesCount(89)
                .build());

        productRepository.save(Product.builder()
                .name("复古手工皮革背包")
                .subTitle("头层牛皮，越用越有味道")
                .artisanId(artisan2.getId())
                .categoryId(leatherCategory.getId())
                .type(1)
                .priceMin(new BigDecimal("1280.00"))
                .mainImages(objectMapper.writeValueAsString(List.of(
                        "https://images.unsplash.com/photo-1548036328-c9fa89d128fa?w=400")))
                .detailHtml("<p>选用意大利进口头层牛皮，手工缝制...</p>")
                .status(Product.STATUS_ON)
                .salesCount(67)
                .build());

        productRepository.save(Product.builder()
                .name("手工植鞣牛皮钱包")
                .subTitle("极简设计，质感生活")
                .artisanId(artisan2.getId())
                .categoryId(leatherCategory.getId())
                .type(2)
                .priceMin(new BigDecimal("399.00"))
                .mainImages(objectMapper.writeValueAsString(List.of(
                        "https://images.unsplash.com/photo-1627123424574-724758594e93?w=400")))
                .detailHtml("<p>采用植鞣工艺处理的优质牛皮...</p>")
                .status(Product.STATUS_ON)
                .salesCount(234)
                .build());

        log.info("Initialized products");
    }

    private void initDemoOrders() {
        User consumer = userRepository.findByUsername("consumer").orElse(null);
        UserAddress defaultAddress = consumer == null
                ? null
                : userAddressRepository.findFirstByUserIdAndIsDefaultAndIsDeleted(consumer.getId(), 1, 0).orElse(null);
        if (consumer == null) {
            return;
        }

        List<Product> products = productRepository.findAll();
        if (products.size() < 2) {
            return;
        }

        createDemoOrder(consumer.getId(), defaultAddress, products.get(0), 1, Order.STATUS_PENDING_PAYMENT, null, 0);
        createDemoOrder(consumer.getId(), defaultAddress, products.get(1), 1, Order.STATUS_PAID, "wechat", 0);
        createDemoOrder(consumer.getId(), defaultAddress, products.get(2 % products.size()), 2, Order.STATUS_SHIPPED, "wechat", 0);
        createDemoOrder(consumer.getId(), defaultAddress, products.get(3 % products.size()), 1, Order.STATUS_COMPLETED, "alipay", 5);
        createDemoOrder(consumer.getId(), defaultAddress, products.get(0), 1, Order.STATUS_REFUNDED, "wechat", 0);

        log.info("Initialized demo orders for consumer/artisan order dashboards");
    }

    private void createDemoOrder(
            Long buyerId,
            UserAddress address,
            Product product,
            Integer quantity,
            String status,
            String paymentMethod,
            Integer reviewRating) {

        BigDecimal totalAmount = product.getPriceMin().multiply(BigDecimal.valueOf(quantity));
        LocalDateTime now = LocalDateTime.now();

        Order order = Order.builder()
                .orderNo(generateOrderNo())
                .userId(buyerId)
                .totalAmount(totalAmount)
                .status(status)
                .paymentMethod(paymentMethod)
                .receiverName(address != null ? address.getReceiverName() : null)
                .receiverMobile(address != null ? address.getMobile() : null)
                .receiverRegion(address != null ? address.getRegion() : null)
                .receiverDetailAddress(address != null ? address.getDetailAddress() : null)
                .receiverPostalCode(address != null ? address.getPostalCode() : null)
                .build();

        if (Order.STATUS_PAID.equals(status) || Order.STATUS_SHIPPED.equals(status)
                || Order.STATUS_COMPLETED.equals(status) || Order.STATUS_REFUNDED.equals(status)) {
            order.setPaymentTime(now.minusDays(3));
        }

        if (Order.STATUS_SHIPPED.equals(status) || Order.STATUS_COMPLETED.equals(status) || Order.STATUS_REFUNDED.equals(status)) {
            order.setLogisticsCompany("SF Express");
            order.setTrackingNo("SF" + System.currentTimeMillis() + new Random().nextInt(1000));
            order.setShippedAt(now.minusDays(2));
        }

        if (Order.STATUS_COMPLETED.equals(status)) {
            order.setCompletedAt(now.minusDays(1));
            if (reviewRating != null && reviewRating > 0) {
                order.setReviewRating(reviewRating);
                order.setReviewContent("做工细致，体验不错");
                order.setReviewedAt(now.minusHours(12));
            }
        }

        if (Order.STATUS_REFUNDED.equals(status)) {
            order.setRefundedAt(now.minusDays(1));
        }

        order = orderRepository.save(order);

        orderItemRepository.save(OrderItem.builder()
                .orderId(order.getId())
                .productId(product.getId())
                .productName(product.getName())
                .productImage(extractFirstImage(product))
                .price(product.getPriceMin())
                .quantity(quantity)
                .build());
    }

    private String extractFirstImage(Product product) {
        try {
            List<String> images = objectMapper.readValue(
                    product.getMainImages() != null ? product.getMainImages() : "[]",
                    new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {
                    });
            return images.isEmpty() ? "" : images.get(0);
        } catch (Exception e) {
            return "";
        }
    }

    private String generateOrderNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = String.format("%04d", new Random().nextInt(10000));
        return "ORD" + timestamp + random;
    }

    private void initCommunityPosts() {
        // 已禁用硬编码社区文章初始化
        // 社区内容应由匠人通过平台自行发布，保持平台内容生态自然生长
        log.info("Community posts initialization disabled - posts should be created by artisans through the platform");
    }
}
