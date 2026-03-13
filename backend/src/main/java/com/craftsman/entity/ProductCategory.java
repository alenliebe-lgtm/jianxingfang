package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 商品分类实体
 * 对应数据库表: product_category
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "product_category")
public class ProductCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 父分类ID (0为根节点)
     */
    @Builder.Default
    @Column(name = "parent_id")
    private Long parentId = 0L;

    /**
     * 分类名称
     */
    @Column(nullable = false, length = 64)
    private String name;

    /**
     * 层级
     */
    @Builder.Default
    @Column
    private Integer level = 1;

    /**
     * 排序权重
     */
    @Builder.Default
    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    /**
     * 图标URL
     */
    @Column(name = "icon_url", length = 255)
    private String iconUrl;

    /**
     * 逻辑删除
     */
    @Builder.Default
    @Column(name = "is_deleted")
    private Integer isDeleted = 0;
}
