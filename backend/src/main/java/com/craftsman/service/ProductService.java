package com.craftsman.service;

import com.craftsman.dto.product.CreateProductRequest;
import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.Product;
import com.craftsman.entity.ProductCategory;
import com.craftsman.entity.User;
import com.craftsman.repository.ProductCategoryRepository;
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

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 商品服务
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /**
     * 获取商品列表(分页+筛选)
     */
    public Page<ProductDTO> getProducts(Long categoryId, String search,
            BigDecimal minPrice, BigDecimal maxPrice,
            int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Product> products = productRepository.findWithFilters(
                categoryId, search, minPrice, maxPrice, pageable);

        return products.map(this::toProductDTO);
    }

    /**
     * 获取商品详情
     */
    public Optional<ProductDTO> getProductById(Long id) {
        return productRepository.findById(id)
                .filter(p -> p.getIsDeleted() == 0)
                .map(this::toProductDTO);
    }

    /**
     * 获取全部商品(管理员)
     */
    public Page<ProductDTO> getAllProductsAdmin(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Product> products = productRepository.findByIsDeleted(0, pageable);
        return products.map(this::toProductDTO);
    }

    /**
     * 更新商品状态
     */
    public void updateProductStatus(Long productId, Integer status) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));
        product.setStatus(status);
        productRepository.save(product);
    }

    /**
     * 获取分类列表
     */
    public List<ProductCategory> getCategories() {
        return categoryRepository.findByIsDeletedOrderBySortOrderAsc(0);
    }

    /**
     * 匠人创建商品
     */
    public ProductDTO createProduct(Long artisanId, CreateProductRequest req) {
        // 将图片列表转为 JSON 字符串
        String imagesJson = "[]";
        if (req.getMainImages() != null && !req.getMainImages().isEmpty()) {
            try {
                imagesJson = objectMapper.writeValueAsString(req.getMainImages());
            } catch (Exception e) {
                imagesJson = "[]";
            }
        }

        Product product = Product.builder()
                .artisanId(artisanId)
                .categoryId(req.getCategoryId())
                .name(req.getName())
                .subTitle(req.getSubTitle())
                .type(req.getType() != null ? req.getType() : 1)
                .mainImages(imagesJson)
                .detailHtml(req.getDetailHtml())
                .priceMin(req.getPriceMin())
                .status(Product.STATUS_ON) // 直接上架
                .salesCount(0)
                .isDeleted(0)
                .build();

        Product saved = productRepository.save(product);
        return toProductDTO(saved);
    }

    /**
     * 获取匠人自己的商品列表
     */
    public List<ProductDTO> getMyProducts(Long artisanId) {
        List<Product> products = productRepository.findByArtisanIdAndIsDeleted(artisanId, 0);
        return products.stream().map(this::toProductDTO).collect(Collectors.toList());
    }

    /**
     * 将实体转换为DTO
     */
    private ProductDTO toProductDTO(Product product) {
        // 获取匠人信息
        User artisan = userRepository.findById(product.getArtisanId()).orElse(null);

        // 获取分类信息
        String categoryName = categoryRepository.findById(product.getCategoryId())
                .map(ProductCategory::getName)
                .orElse("未分类");

        // 解析JSON图片列表
        List<String> images = parseJsonArray(product.getMainImages());

        return ProductDTO.builder()
                .id(product.getId().toString())
                .name(product.getName())
                .price(product.getPriceMin())
                .images(images)
                .artisanId(product.getArtisanId().toString())
                .artisanName(artisan != null ? artisan.getNickname() : "未知匠人")
                .artisanAvatar(artisan != null ? artisan.getAvatar() : "")
                .category(categoryName)
                .material(Collections.emptyList()) // 简化处理
                .style("") // 简化处理
                .description(product.getSubTitle() != null ? product.getSubTitle() : "")
                .story(product.getDetailHtml())
                .tags(Collections.emptyList()) // 简化处理
                .rating(4.5) // 默认评分
                .reviewCount(0) // 默认评论数
                .stock(10) // 默认库存
                .status(product.getStatus() == 1 ? "active" : "banned")
                .createdAt(product.getCreatedAt() != null
                        ? product.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .build();
    }

    /**
     * 解析JSON数组字符串
     */
    private List<String> parseJsonArray(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
