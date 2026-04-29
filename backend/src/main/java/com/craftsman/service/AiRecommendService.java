package com.craftsman.service;

import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.Product;
import com.craftsman.entity.ProductCategory;
import com.craftsman.entity.User;
import com.craftsman.entity.UserFavoriteProduct;
import com.craftsman.entity.UserProductView;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductCategoryRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserFavoriteProductRepository;
import com.craftsman.repository.UserProductViewRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiRecommendService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserProductViewRepository userProductViewRepository;
    private final UserFavoriteProductRepository userFavoriteProductRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void recordProductView(Long userId, Long productId) {
        ensureConsumer(userId);
        productRepository.findById(productId)
                .filter(product -> product.getIsDeleted() == 0 && product.getStatus() == Product.STATUS_ON)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        UserProductView view = userProductViewRepository.findByUserIdAndProductId(userId, productId)
                .orElse(UserProductView.builder()
                        .userId(userId)
                        .productId(productId)
                        .viewCount(0)
                        .build());
        view.setViewCount((view.getViewCount() == null ? 0 : view.getViewCount()) + 1);
        userProductViewRepository.save(view);
    }

    @Transactional
    public void addFavorite(Long userId, Long productId) {
        ensureConsumer(userId);
        productRepository.findById(productId)
                .filter(product -> product.getIsDeleted() == 0 && product.getStatus() == Product.STATUS_ON)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        if (userFavoriteProductRepository.existsByUserIdAndProductId(userId, productId)) {
            return;
        }
        userFavoriteProductRepository.save(UserFavoriteProduct.builder()
                .userId(userId)
                .productId(productId)
                .build());
    }

    @Transactional
    public void removeFavorite(Long userId, Long productId) {
        ensureConsumer(userId);
        userFavoriteProductRepository.deleteByUserIdAndProductId(userId, productId);
    }

    public List<Long> getFavoriteProductIds(Long userId) {
        ensureConsumer(userId);
        return userFavoriteProductRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(UserFavoriteProduct::getProductId)
                .distinct()
                .toList();
    }

    public RecommendResult recommend(Long userId, String requirementDescription) {
        ensureConsumer(userId);

        String normalizedRequirement = normalizeBlank(requirementDescription);
        BehaviorProfile profile = buildBehaviorProfile(userId);

        List<Product> catalog = productRepository.findByStatusAndIsDeleted(Product.STATUS_ON, 0, Pageable.unpaged())
                .getContent();
        if (catalog.isEmpty()) {
            return RecommendResult.builder()
                    .recommendations(List.of())
                    .productRecommendations(List.of())
                    .behaviorSummary(buildBehaviorSummary(profile))
                    .summary("当前平台还没有可推荐的作品。")
                    .build();
        }

        Map<Long, User> artisanMap = userRepository.findAllById(
                catalog.stream().map(Product::getArtisanId).filter(id -> id != null).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, String> categoryMap = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName));

        List<ScoredProduct> scoredProducts = catalog.stream()
                .map(product -> scoreProduct(product, profile, normalizedRequirement, artisanMap, categoryMap))
                .filter(item -> item.score() > 0 || profile.hasBehavior() || normalizedRequirement != null)
                .filter(item -> !profile.purchasedProductIds().contains(item.product().getId()))
                .filter(item -> !profile.favoriteProductIds().contains(item.product().getId()))
                .sorted(Comparator.comparingDouble(ScoredProduct::score).reversed())
                .toList();

        if (scoredProducts.isEmpty()) {
            scoredProducts = catalog.stream()
                    .map(product -> scoreProduct(product, profile, normalizedRequirement, artisanMap, categoryMap))
                    .sorted(Comparator.comparingDouble(ScoredProduct::score).reversed())
                    .toList();
        }

        List<ProductRecommendation> productRecommendations = scoredProducts.stream()
                .limit(6)
                .map(item -> toProductRecommendation(item, artisanMap, categoryMap, normalizedRequirement))
                .toList();

        Map<Long, List<ScoredProduct>> productsByArtisan = scoredProducts.stream()
                .collect(Collectors.groupingBy(item -> item.product().getArtisanId(), LinkedHashMap::new, Collectors.toList()));

        List<ArtisanRecommendation> artisanRecommendations = productsByArtisan.entrySet().stream()
                .map(entry -> toArtisanRecommendation(
                        entry.getKey(),
                        entry.getValue(),
                        artisanMap.get(entry.getKey()),
                        profile,
                        normalizedRequirement))
                .filter(item -> item != null)
                .sorted(Comparator.comparingInt(ArtisanRecommendation::getMatchScore).reversed())
                .limit(3)
                .toList();

        return RecommendResult.builder()
                .recommendations(artisanRecommendations)
                .productRecommendations(productRecommendations)
                .behaviorSummary(buildBehaviorSummary(profile))
                .summary(buildSummary(profile, normalizedRequirement, productRecommendations, artisanRecommendations))
                .build();
    }

    private BehaviorProfile buildBehaviorProfile(Long userId) {
        List<UserProductView> views = userProductViewRepository.findByUserIdOrderByLastViewedAtDesc(userId);
        List<UserFavoriteProduct> favorites = userFavoriteProductRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Order> paidOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(order -> Set.of(Order.STATUS_PAID, Order.STATUS_SHIPPED, Order.STATUS_COMPLETED)
                        .contains(order.getStatus()))
                .toList();

        Set<Long> productIds = new LinkedHashSet<>();
        views.forEach(view -> productIds.add(view.getProductId()));
        favorites.forEach(favorite -> productIds.add(favorite.getProductId()));

        List<OrderItem> orderItems = paidOrders.isEmpty()
                ? List.of()
                : orderItemRepository.findByOrderIdIn(paidOrders.stream().map(Order::getId).toList());
        orderItems.forEach(item -> productIds.add(item.getProductId()));

        Map<Long, Product> productMap = productIds.isEmpty()
                ? Map.of()
                : productRepository.findAllById(productIds).stream()
                        .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, String> categoryMap = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName));

        Map<String, Double> categoryWeights = new HashMap<>();
        Map<String, Double> materialWeights = new HashMap<>();
        Map<String, Double> styleWeights = new HashMap<>();
        Map<String, Double> tagWeights = new HashMap<>();
        Map<Long, Double> artisanWeights = new HashMap<>();
        Set<Long> viewedProductIds = views.stream().map(UserProductView::getProductId).collect(Collectors.toSet());
        Set<Long> favoriteProductIds = favorites.stream().map(UserFavoriteProduct::getProductId).collect(Collectors.toSet());
        Set<Long> purchasedProductIds = new HashSet<>();

        int totalViewCount = 0;

        for (UserProductView view : views) {
            Product product = productMap.get(view.getProductId());
            if (product == null) {
                continue;
            }
            int safeViewCount = view.getViewCount() == null ? 1 : Math.max(1, view.getViewCount());
            totalViewCount += safeViewCount;
            double weight = Math.min(6D, safeViewCount * 1.5D);
            applyProductPreference(product, weight, categoryWeights, materialWeights, styleWeights, tagWeights,
                    artisanWeights, categoryMap);
        }

        for (UserFavoriteProduct favorite : favorites) {
            Product product = productMap.get(favorite.getProductId());
            if (product == null) {
                continue;
            }
            applyProductPreference(product, 7D, categoryWeights, materialWeights, styleWeights, tagWeights,
                    artisanWeights, categoryMap);
        }

        for (OrderItem orderItem : orderItems) {
            Product product = productMap.get(orderItem.getProductId());
            if (product == null) {
                continue;
            }
            purchasedProductIds.add(orderItem.getProductId());
            double weight = 9D + Math.max(0, orderItem.getQuantity() - 1) * 2D;
            applyProductPreference(product, weight, categoryWeights, materialWeights, styleWeights, tagWeights,
                    artisanWeights, categoryMap);
        }

        List<String> preferenceTags = topEntries(tagWeights, 3);
        if (preferenceTags.size() < 3) {
            mergeTopEntries(preferenceTags, styleWeights, 3);
        }
        if (preferenceTags.size() < 3) {
            mergeTopEntries(preferenceTags, categoryWeights, 3);
        }

        return new BehaviorProfile(
                totalViewCount,
                favoriteProductIds.size(),
                purchasedProductIds.size(),
                categoryWeights,
                materialWeights,
                styleWeights,
                tagWeights,
                artisanWeights,
                viewedProductIds,
                favoriteProductIds,
                purchasedProductIds,
                preferenceTags);
    }

    private void mergeTopEntries(List<String> target, Map<String, Double> source, int limit) {
        for (String entry : topEntries(source, limit)) {
            if (target.size() >= limit) {
                return;
            }
            if (!target.contains(entry)) {
                target.add(entry);
            }
        }
    }

    private void applyProductPreference(
            Product product,
            double weight,
            Map<String, Double> categoryWeights,
            Map<String, Double> materialWeights,
            Map<String, Double> styleWeights,
            Map<String, Double> tagWeights,
            Map<Long, Double> artisanWeights,
            Map<Long, String> categoryMap) {

        String categoryName = categoryMap.getOrDefault(product.getCategoryId(), "未分类");
        categoryWeights.merge(categoryName, weight, Double::sum);

        String style = normalizeBlank(product.getStyle());
        if (style != null) {
            styleWeights.merge(style, weight, Double::sum);
        }

        for (String material : resolveMaterials(product)) {
            materialWeights.merge(material, weight, Double::sum);
        }
        for (String tag : resolveTags(product)) {
            tagWeights.merge(tag, weight, Double::sum);
        }
        if (product.getArtisanId() != null) {
            artisanWeights.merge(product.getArtisanId(), weight, Double::sum);
        }
    }

    private ScoredProduct scoreProduct(
            Product product,
            BehaviorProfile profile,
            String requirement,
            Map<Long, User> artisanMap,
            Map<Long, String> categoryMap) {

        double behaviorScore = 0D;
        String categoryName = categoryMap.getOrDefault(product.getCategoryId(), "未分类");
        behaviorScore += profile.categoryWeights().getOrDefault(categoryName, 0D) * 1.8D;

        String style = normalizeBlank(product.getStyle());
        if (style != null) {
            behaviorScore += profile.styleWeights().getOrDefault(style, 0D) * 2D;
        }

        for (String material : resolveMaterials(product)) {
            behaviorScore += profile.materialWeights().getOrDefault(material, 0D) * 1.6D;
        }
        for (String tag : resolveTags(product)) {
            behaviorScore += profile.tagWeights().getOrDefault(tag, 0D) * 2.2D;
        }
        behaviorScore += profile.artisanWeights().getOrDefault(product.getArtisanId(), 0D) * 0.9D;

        double popularityScore = Math.min(24D, (product.getSalesCount() == null ? 0 : product.getSalesCount()) * 0.8D)
                + Math.min(10D, estimateReviewScore(product) * 2D);

        double requirementScore = matchRequirement(product, requirement, categoryName,
                artisanMap.get(product.getArtisanId()));

        double freshnessBonus = profile.viewedProductIds().contains(product.getId()) ? 1.5D : 0D;
        double totalScore = behaviorScore + popularityScore + requirementScore + freshnessBonus;

        return new ScoredProduct(product, totalScore, behaviorScore, popularityScore, requirementScore, categoryName);
    }

    private double estimateReviewScore(Product product) {
        int salesCount = product.getSalesCount() == null ? 0 : product.getSalesCount();
        return salesCount >= 10 ? 4.8D : salesCount >= 5 ? 4.6D : salesCount >= 1 ? 4.4D : 4.2D;
    }

    private double matchRequirement(Product product, String requirement, String categoryName, User artisan) {
        if (requirement == null) {
            return 0D;
        }

        String haystack = String.join(" ",
                safeLower(product.getName()),
                safeLower(product.getSubTitle()),
                safeLower(categoryName),
                safeLower(product.getStyle()),
                safeLower(String.join(" ", resolveMaterials(product))),
                safeLower(String.join(" ", resolveTags(product))),
                safeLower(artisan != null ? artisan.getNickname() : ""),
                safeLower(artisan != null ? artisan.getSkills() : ""));

        double score = haystack.contains(requirement) ? 12D : 0D;
        for (String token : extractRequirementTokens(requirement)) {
            if (haystack.contains(token)) {
                score += 4D;
            }
        }
        return Math.min(score, 24D);
    }

    private ProductRecommendation toProductRecommendation(
            ScoredProduct item,
            Map<Long, User> artisanMap,
            Map<Long, String> categoryMap,
            String requirement) {

        Product product = item.product();
        User artisan = artisanMap.get(product.getArtisanId());

        return ProductRecommendation.builder()
                .productId(product.getId())
                .name(product.getName())
                .price(product.getPriceMin())
                .image(resolvePrimaryImage(product))
                .artisanId(product.getArtisanId())
                .artisanName(resolveDisplayName(artisan))
                .artisanAvatar(artisan != null ? artisan.getAvatar() : "")
                .category(categoryMap.getOrDefault(product.getCategoryId(), "未分类"))
                .style(resolveStyle(product))
                .tags(resolveTags(product))
                .reason(buildProductReason(item, artisan, requirement))
                .matchScore(normalizeScore(item.score()))
                .build();
    }

    private ArtisanRecommendation toArtisanRecommendation(
            Long artisanId,
            List<ScoredProduct> scoredProducts,
            User artisan,
            BehaviorProfile profile,
            String requirement) {
        if (artisanId == null || artisan == null || scoredProducts == null || scoredProducts.isEmpty()) {
            return null;
        }

        int totalSales = scoredProducts.stream()
                .map(ScoredProduct::product)
                .mapToInt(product -> product.getSalesCount() == null ? 0 : product.getSalesCount())
                .sum();

        double rawScore = scoredProducts.stream().mapToDouble(ScoredProduct::score).sum()
                + profile.artisanWeights().getOrDefault(artisanId, 0D) * 2D;

        return ArtisanRecommendation.builder()
                .artisanId(artisanId)
                .artisanName(resolveDisplayName(artisan))
                .avatar(artisan.getAvatar())
                .productCount(scoredProducts.size())
                .totalSales(totalSales)
                .reason(buildArtisanReason(scoredProducts, profile, artisan, requirement))
                .matchScore(normalizeScore(rawScore))
                .productNames(scoredProducts.stream()
                        .map(ScoredProduct::product)
                        .map(Product::getName)
                        .distinct()
                        .limit(3)
                        .toList())
                .build();
    }

    private BehaviorSummary buildBehaviorSummary(BehaviorProfile profile) {
        return BehaviorSummary.builder()
                .viewedProducts(profile.totalViewedProducts())
                .favoriteProducts(profile.favoriteProductCount())
                .orderedProducts(profile.orderedProductCount())
                .preferenceTags(profile.preferenceTags())
                .build();
    }

    private String buildSummary(
            BehaviorProfile profile,
            String requirement,
            List<ProductRecommendation> productRecommendations,
            List<ArtisanRecommendation> artisanRecommendations) {
        if (!profile.hasBehavior() && requirement == null) {
            return "你还没有足够的浏览、收藏或下单记录，当前先根据平台热门作品与匠人进行推荐。";
        }

        List<String> segments = new ArrayList<>();
        if (profile.totalViewedProducts() > 0) {
            segments.add("浏览记录");
        }
        if (profile.favoriteProductCount() > 0) {
            segments.add("收藏偏好");
        }
        if (profile.orderedProductCount() > 0) {
            segments.add("下单记录");
        }

        String base = segments.isEmpty()
                ? "已结合你输入的需求细化推荐"
                : "已结合你的" + String.join("、", segments) + "进行推荐";

        if (requirement != null) {
            base += "，并同步参考了当前输入的需求描述";
        }
        if (!profile.preferenceTags().isEmpty()) {
            base += "。当前识别到的偏好重点包括：" + String.join("、", profile.preferenceTags()) + "。";
        } else {
            base += "。";
        }

        if (!productRecommendations.isEmpty() && !artisanRecommendations.isEmpty()) {
            base += " 优先给你展示更匹配的作品，同时补充更适合继续沟通的匠人。";
        }
        return base;
    }

    private String buildProductReason(ScoredProduct item, User artisan, String requirement) {
        Product product = item.product();
        List<String> parts = new ArrayList<>();

        if (item.behaviorScore() > 0) {
            if (!resolveTags(product).isEmpty()) {
                parts.add("与你近期偏好的「" + resolveTags(product).get(0) + "」标签接近");
            } else if (normalizeBlank(product.getStyle()) != null) {
                parts.add("与你近期关注的「" + resolveStyle(product) + "」风格相近");
            } else {
                parts.add("与你近期浏览和收藏的作品方向一致");
            }
        }
        if (item.requirementScore() > 0 && requirement != null) {
            parts.add("与本次需求描述匹配度较高");
        }
        if ((product.getSalesCount() == null ? 0 : product.getSalesCount()) > 0) {
            parts.add("近期成交表现不错");
        }
        if (artisan != null && item.behaviorScore() > 0) {
            parts.add("来自你可能会继续关注的匠人「" + resolveDisplayName(artisan) + "」");
        }

        if (parts.isEmpty()) {
            return "综合商品热度、口碑和风格相似度推荐给你。";
        }
        return String.join("，", parts) + "。";
    }

    private String buildArtisanReason(
            List<ScoredProduct> scoredProducts,
            BehaviorProfile profile,
            User artisan,
            String requirement) {
        Product bestProduct = scoredProducts.get(0).product();
        List<String> parts = new ArrayList<>();

        if (profile.artisanWeights().getOrDefault(artisan.getId(), 0D) > 0) {
            parts.add("你对该匠人的作品已有明显兴趣");
        }
        if (!resolveTags(bestProduct).isEmpty()) {
            parts.add("其作品覆盖你偏好的「" + resolveTags(bestProduct).get(0) + "」方向");
        } else {
            parts.add("其作品风格与近期行为偏好接近");
        }
        if (requirement != null && scoredProducts.stream().anyMatch(item -> item.requirementScore() > 0)) {
            parts.add("也更贴近你当前输入的需求描述");
        }

        return String.join("，", parts) + "。";
    }

    private int normalizeScore(double score) {
        int normalized = (int) Math.round(Math.min(99D, 55D + score / 3.2D));
        return Math.max(60, normalized);
    }

    private List<String> topEntries(Map<String, Double> weights, int limit) {
        return weights.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .filter(value -> value != null && !value.isBlank())
                .limit(limit)
                .toList();
    }

    private String resolvePrimaryImage(Product product) {
        List<String> images = parseJsonArray(product.getMainImages());
        return images.isEmpty() ? "" : images.get(0);
    }

    private List<String> resolveMaterials(Product product) {
        return parseJsonArray(product.getMaterialJson());
    }

    private List<String> resolveTags(Product product) {
        return parseJsonArray(product.getTagsJson());
    }

    private String resolveStyle(Product product) {
        return normalizeBlank(product.getStyle()) != null ? product.getStyle().trim() : "匠心原创";
    }

    private List<String> parseJsonArray(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> values = objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
            return values == null
                    ? List.of()
                    : values.stream()
                            .map(this::normalizeBlank)
                            .filter(value -> value != null)
                            .toList();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<String> extractRequirementTokens(String requirement) {
        if (requirement == null) {
            return List.of();
        }
        return List.of(requirement
                .replace('，', ' ')
                .replace('。', ' ')
                .replace('、', ' ')
                .replace(',', ' ')
                .replace('.', ' ')
                .replace('/', ' ')
                .replace('-', ' ')
                .split("\\s+")).stream()
                .map(this::normalizeBlank)
                .filter(token -> token != null && token.length() >= 2)
                .distinct()
                .limit(8)
                .toList();
    }

    private String normalizeBlank(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String safeLower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private String resolveDisplayName(User user) {
        if (user == null) {
            return "未知匠人";
        }
        if (normalizeBlank(user.getNickname()) != null) {
            return user.getNickname().trim();
        }
        return user.getUsername();
    }

    private void ensureConsumer(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        if (!user.isConsumer() && !user.isArtisan()) {
            throw new RuntimeException("当前账号暂不支持个性化推荐");
        }
    }

    private record ScoredProduct(
            Product product,
            double score,
            double behaviorScore,
            double popularityScore,
            double requirementScore,
            String categoryName) {
    }

    private record BehaviorProfile(
            int totalViewedProducts,
            int favoriteProductCount,
            int orderedProductCount,
            Map<String, Double> categoryWeights,
            Map<String, Double> materialWeights,
            Map<String, Double> styleWeights,
            Map<String, Double> tagWeights,
            Map<Long, Double> artisanWeights,
            Set<Long> viewedProductIds,
            Set<Long> favoriteProductIds,
            Set<Long> purchasedProductIds,
            List<String> preferenceTags) {
        boolean hasBehavior() {
            return totalViewedProducts > 0 || favoriteProductCount > 0 || orderedProductCount > 0;
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecommendResult {
        private List<ArtisanRecommendation> recommendations;
        private List<ProductRecommendation> productRecommendations;
        private BehaviorSummary behaviorSummary;
        private String summary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BehaviorSummary {
        private Integer viewedProducts;
        private Integer favoriteProducts;
        private Integer orderedProducts;
        private List<String> preferenceTags;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductRecommendation {
        private Long productId;
        private String name;
        private BigDecimal price;
        private String image;
        private Long artisanId;
        private String artisanName;
        private String artisanAvatar;
        private String category;
        private String style;
        private List<String> tags;
        private String reason;
        private Integer matchScore;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArtisanRecommendation {
        private Long artisanId;
        private String artisanName;
        private String avatar;
        private int productCount;
        private int totalSales;
        private String reason;
        private int matchScore;
        private List<String> productNames;
    }
}
