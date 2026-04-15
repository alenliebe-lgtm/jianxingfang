package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.dto.product.CreateProductRequest;
import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.ProductCategory;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品控制器
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final UserRepository userRepository;

    /**
     * 获取商品列表(支持筛选和分页)
     * GET
     * /api/products?category=1&search=陶瓷&minPrice=100&maxPrice=500&page=0&size=10
     */
    @GetMapping
    public ApiResponse<Page<ProductDTO>> getProducts(
            @RequestParam(required = false) Long artisanId,
            @RequestParam(required = false) Long category,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String material,
            @RequestParam(required = false) String style,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<ProductDTO> products = productService.getProducts(
                artisanId, category, search, minPrice, maxPrice, material, style, tag, page, size);
        return ApiResponse.success(products);
    }

    /**
     * 获取商品详情
     * GET /api/products/{id}
     */
    @GetMapping("/{id}")
    public ApiResponse<ProductDTO> getProductById(@PathVariable Long id) {
        return productService.getProductById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.notFound("商品不存在"));
    }

    /**
     * 获取分类列表
     * GET /api/products/categories
     */
    @GetMapping("/categories")
    public ApiResponse<List<ProductCategory>> getCategories() {
        return ApiResponse.success(productService.getCategories());
    }

    @GetMapping("/filters")
    public ApiResponse<ProductService.ProductFilterOptionsDTO> getFilterOptions() {
        return ApiResponse.success(productService.getFilterOptions());
    }

    /**
     * 匠人上架新商品
     * POST /api/products
     */
    @PostMapping
    public ApiResponse<ProductDTO> createProduct(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody CreateProductRequest request) {
        try {
            User user = getCurrentUser(userDetails);
            if (!user.isArtisan()) {
                return ApiResponse.error("只有匠人才能上架商品");
            }
            ProductDTO product = productService.createProduct(user.getId(), request);
            return ApiResponse.success("商品上架成功", product);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取当前匠人自己的商品列表
     * GET /api/products/my
     */
    @GetMapping("/my")
    public ApiResponse<List<ProductDTO>> getMyProducts(@AuthenticationPrincipal UserDetails userDetails) {
        try {
            Long userId = getCurrentUser(userDetails).getId();
            return ApiResponse.success(productService.getMyProducts(userId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取当前用户
     */
    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }
}
