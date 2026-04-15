package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.ProductCategory;
import com.craftsman.repository.ProductCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 分类管理控制器(后台管理)
 */
@RestController
@RequestMapping("/api/admin/categories")
@RequiredArgsConstructor
public class CategoryAdminController {

    private final ProductCategoryRepository categoryRepository;

    /**
     * 获取所有分类列表(树形)
     */
    @GetMapping
    public ApiResponse<List<CategoryDTO>> getCategories() {
        List<ProductCategory> categories = categoryRepository.findByIsDeletedOrderBySortOrderAsc(0);
        List<CategoryDTO> dtos = categories.stream()
                .map(this::toDTO)
                .toList();
        return ApiResponse.success(dtos);
    }

    /**
     * 创建分类
     */
    @PostMapping
    public ApiResponse<CategoryDTO> createCategory(@RequestBody CategoryRequest request) {
        // 检查名称是否重复
        List<ProductCategory> existing = categoryRepository.findByIsDeletedOrderBySortOrderAsc(0);
        boolean nameExists = existing.stream()
                .anyMatch(c -> c.getName().equals(request.getName()));
        if (nameExists) {
            return ApiResponse.error("分类名称已存在");
        }

        ProductCategory category = ProductCategory.builder()
                .parentId(request.getParentId() != null ? request.getParentId() : 0L)
                .name(request.getName())
                .level(request.getLevel() != null ? request.getLevel() : 1)
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .iconUrl(request.getIconUrl())
                .isDeleted(0)
                .build();

        ProductCategory saved = categoryRepository.save(category);
        return ApiResponse.success("分类创建成功", toDTO(saved));
    }

    /**
     * 更新分类
     */
    @PutMapping("/{id}")
    public ApiResponse<CategoryDTO> updateCategory(
            @PathVariable Long id,
            @RequestBody CategoryRequest request) {
        ProductCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("分类不存在"));

        if (category.getIsDeleted() == 1) {
            return ApiResponse.error("分类已被删除");
        }

        // 检查名称是否与其他分类重复
        List<ProductCategory> existing = categoryRepository.findByIsDeletedOrderBySortOrderAsc(0);
        boolean nameExists = existing.stream()
                .anyMatch(c -> !c.getId().equals(id) && c.getName().equals(request.getName()));
        if (nameExists) {
            return ApiResponse.error("分类名称已存在");
        }

        category.setName(request.getName());
        if (request.getParentId() != null) {
            category.setParentId(request.getParentId());
        }
        if (request.getLevel() != null) {
            category.setLevel(request.getLevel());
        }
        if (request.getSortOrder() != null) {
            category.setSortOrder(request.getSortOrder());
        }
        if (request.getIconUrl() != null) {
            category.setIconUrl(request.getIconUrl());
        }

        ProductCategory saved = categoryRepository.save(category);
        return ApiResponse.success("分类更新成功", toDTO(saved));
    }

    /**
     * 删除分类
     */
    @DeleteMapping("/{id}")
    public ApiResponse<String> deleteCategory(@PathVariable Long id) {
        ProductCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("分类不存在"));

        // 检查是否有子分类
        List<ProductCategory> children = categoryRepository.findByParentIdAndIsDeletedOrderBySortOrderAsc(id, 0);
        if (!children.isEmpty()) {
            return ApiResponse.error("该分类下存在子分类，无法删除");
        }

        category.setIsDeleted(1);
        categoryRepository.save(category);
        return ApiResponse.success("分类已删除");
    }

    /**
     * 更新分类排序
     */
    @PutMapping("/{id}/sort")
    public ApiResponse<String> updateSort(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        ProductCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("分类不存在"));

        Integer sortOrder = body.get("sortOrder");
        if (sortOrder != null) {
            category.setSortOrder(sortOrder);
            categoryRepository.save(category);
        }
        return ApiResponse.success("排序已更新");
    }

    private CategoryDTO toDTO(ProductCategory category) {
        return CategoryDTO.builder()
                .id(category.getId())
                .parentId(category.getParentId())
                .name(category.getName())
                .level(category.getLevel())
                .sortOrder(category.getSortOrder())
                .iconUrl(category.getIconUrl())
                .build();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CategoryDTO {
        private Long id;
        private Long parentId;
        private String name;
        private Integer level;
        private Integer sortOrder;
        private String iconUrl;
    }

    @lombok.Data
    public static class CategoryRequest {
        private Long parentId;
        private String name;
        private Integer level;
        private Integer sortOrder;
        private String iconUrl;
    }
}
