package com.craftsman.service;

import com.craftsman.dto.product.CreateProductRequest;
import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.Order;
import com.craftsman.entity.Product;
import com.craftsman.entity.ProductCategory;
import com.craftsman.entity.User;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductCategoryRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserFollowArtisanRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final UserFollowArtisanRepository userFollowArtisanRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public Page<ProductDTO> getProducts(
            Long artisanId,
            Long categoryId,
            String search,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String material,
            String style,
            String tag,
            int page,
            int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Product> products = productRepository.findWithFilters(
                artisanId,
                categoryId,
                normalizeBlank(search),
                minPrice,
                maxPrice,
                normalizeBlank(material),
                normalizeBlank(style),
                normalizeBlank(tag),
                pageable);

        Map<Long, ReviewStats> reviewStats = summarizeReviews(products.getContent());
        return products.map(product -> toProductDTO(product, reviewStats.get(product.getId()), false));
    }

    public Optional<ProductDTO> getProductById(Long id) {
        return productRepository.findById(id)
                .filter(product -> product.getIsDeleted() == 0)
                .map(product -> {
                    ReviewStats stats = summarizeSingleProductReview(product.getId());
                    return toProductDTO(product, stats, true);
                });
    }

    public Page<ProductDTO> getAllProductsAdmin(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Product> products = productRepository.findByIsDeleted(0, pageable);
        Map<Long, ReviewStats> reviewStats = summarizeReviews(products.getContent());
        return products.map(product -> toProductDTO(product, reviewStats.get(product.getId()), false));
    }

    public void updateProductStatus(Long productId, Integer status) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));
        product.setStatus(status);
        productRepository.save(product);
    }

    public List<ProductCategory> getCategories() {
        return categoryRepository.findByIsDeletedOrderBySortOrderAsc(0);
    }

    public ProductFilterOptionsDTO getFilterOptions() {
        List<Product> products = productRepository.findByStatusAndIsDeleted(Product.STATUS_ON, 0, Pageable.unpaged()).getContent();
        Set<String> materials = new LinkedHashSet<>();
        Set<String> styles = new LinkedHashSet<>();
        Set<String> tags = new LinkedHashSet<>();

        for (Product product : products) {
            materials.addAll(resolveMaterials(product));
            if (product.getStyle() != null && !product.getStyle().isBlank()) {
                styles.add(product.getStyle().trim());
            }
            tags.addAll(resolveTags(product));
        }

        return ProductFilterOptionsDTO.builder()
                .materials(new ArrayList<>(materials))
                .styles(new ArrayList<>(styles))
                .tags(new ArrayList<>(tags))
                .build();
    }

    public ProductDTO createProduct(Long artisanId, CreateProductRequest req) {
        String imagesJson = toJson(req.getMainImages());

        Product product = Product.builder()
                .artisanId(artisanId)
                .categoryId(req.getCategoryId())
                .name(req.getName())
                .subTitle(req.getSubTitle())
                .type(req.getType() != null ? req.getType() : 1)
                .mainImages(imagesJson)
                .detailHtml(req.getDetailHtml())
                .materialJson(toJson(req.getMaterial()))
                .style(normalizeBlank(req.getStyle()))
                .tagsJson(toJson(req.getTags()))
                .priceMin(req.getPriceMin())
                .status(Product.STATUS_ON)
                .salesCount(0)
                .isDeleted(0)
                .build();

        Product saved = productRepository.save(product);
        return toProductDTO(saved, null, false);
    }

    public List<ProductDTO> getMyProducts(Long artisanId) {
        List<Product> products = productRepository.findByArtisanIdAndIsDeleted(artisanId, 0);
        Map<Long, ReviewStats> reviewStats = summarizeReviews(products);
        return products.stream()
                .map(product -> toProductDTO(product, reviewStats.get(product.getId()), false))
                .collect(Collectors.toList());
    }

    private Map<Long, ReviewStats> summarizeReviews(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return Map.of();
        }

        List<Long> productIds = products.stream().map(Product::getId).toList();
        return orderRepository.summarizeProductReviews(productIds).stream()
                .collect(Collectors.toMap(
                        OrderRepository.ProductReviewAggregate::getProductId,
                        aggregate -> new ReviewStats(
                                aggregate.getAverageRating(),
                                aggregate.getReviewCount() == null ? 0 : aggregate.getReviewCount().intValue(),
                                List.of())));
    }

    private ReviewStats summarizeSingleProductReview(Long productId) {
        List<Order> reviewedOrders = orderRepository.findReviewedOrdersByProductId(productId);
        if (reviewedOrders.isEmpty()) {
            return new ReviewStats(0D, 0, List.of());
        }

        double average = reviewedOrders.stream()
                .map(Order::getReviewRating)
                .filter(rating -> rating != null)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0D);

        Map<Long, User> buyerMap = userRepository.findAllById(
                reviewedOrders.stream().map(Order::getUserId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<ProductDTO.ReviewDTO> reviews = reviewedOrders.stream()
                .limit(8)
                .map(order -> ProductDTO.ReviewDTO.builder()
                        .buyerName(resolveBuyerName(buyerMap.get(order.getUserId())))
                        .rating(order.getReviewRating())
                        .content(order.getReviewContent())
                        .reviewedAt(order.getReviewedAt() != null
                                ? order.getReviewedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                : null)
                        .build())
                .toList();

        return new ReviewStats(average, reviewedOrders.size(), reviews);
    }

    private ProductDTO toProductDTO(Product product, ReviewStats stats, boolean includeReviews) {
        User artisan = userRepository.findById(product.getArtisanId()).orElse(null);
        String categoryName = categoryRepository.findById(product.getCategoryId())
                .map(ProductCategory::getName)
                .orElse("未分类");
        List<String> images = parseJsonArray(product.getMainImages());

        ReviewStats safeStats = stats != null ? stats : new ReviewStats(0D, 0, List.of());
        List<String> materials = resolveMaterials(product);
        List<String> tags = resolveTags(product);
        String style = resolveStyle(product);

        return ProductDTO.builder()
                .id(product.getId().toString())
                .name(product.getName())
                .price(product.getPriceMin())
                .images(images)
                .artisanId(product.getArtisanId().toString())
                .artisanName(artisan != null ? resolveDisplayName(artisan) : "未知匠人")
                .artisanAvatar(artisan != null ? artisan.getAvatar() : "")
                .artisanFollowerCount(Math.toIntExact(userFollowArtisanRepository.countByArtisanId(product.getArtisanId())))
                .category(categoryName)
                .material(materials)
                .style(style)
                .description(product.getSubTitle() != null ? product.getSubTitle() : "")
                .story(product.getDetailHtml())
                .tags(tags)
                .rating(roundRating(safeStats.averageRating()))
                .reviewCount(safeStats.reviewCount())
                .salesCount(product.getSalesCount() == null ? 0 : product.getSalesCount())
                .stock(10)
                .status(product.getStatus() == 1 ? "active" : "banned")
                .createdAt(product.getCreatedAt() != null
                        ? product.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .reviews(includeReviews ? safeStats.reviews() : List.of())
                .build();
    }

    private List<String> resolveMaterials(Product product) {
        List<String> materials = parseJsonArray(product.getMaterialJson());
        if (!materials.isEmpty()) {
            return materials;
        }
        String categoryName = categoryRepository.findById(product.getCategoryId())
                .map(ProductCategory::getName)
                .orElse("");
        if ("陶瓷".equals(categoryName)) {
            return List.of("高岭土", "釉料");
        }
        if ("皮具".equals(categoryName)) {
            return List.of("植鞣牛皮", "黄铜五金");
        }
        return Collections.emptyList();
    }

    private List<String> resolveTags(Product product) {
        List<String> tags = parseJsonArray(product.getTagsJson());
        if (!tags.isEmpty()) {
            return tags;
        }
        if (product.getType() != null && product.getType() == 2) {
            return List.of("支持定制");
        }
        return List.of();
    }

    private String resolveStyle(Product product) {
        if (product.getStyle() != null && !product.getStyle().isBlank()) {
            return product.getStyle().trim();
        }
        String categoryName = categoryRepository.findById(product.getCategoryId())
                .map(ProductCategory::getName)
                .orElse("");
        if ("陶瓷".equals(categoryName)) {
            return "东方雅致";
        }
        if ("皮具".equals(categoryName)) {
            return "复古手作";
        }
        return "匠心原创";
    }

    private String resolveBuyerName(User buyer) {
        if (buyer == null) {
            return "匿名买家";
        }
        String displayName = resolveDisplayName(buyer);
        if (displayName.length() <= 1) {
            return displayName + "**";
        }
        return displayName.charAt(0) + "**";
    }

    private String resolveDisplayName(User user) {
        if (user == null) {
            return "";
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return user.getUsername();
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values.stream()
                    .map(value -> value == null ? null : value.trim())
                    .filter(value -> value != null && !value.isBlank())
                    .toList());
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> parseJsonArray(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String normalizeBlank(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private double roundRating(double rating) {
        return Math.round(rating * 10.0) / 10.0;
    }

    private record ReviewStats(Double averageRating, Integer reviewCount, List<ProductDTO.ReviewDTO> reviews) {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductFilterOptionsDTO {
        private List<String> materials;
        private List<String> styles;
        private List<String> tags;
    }
}
