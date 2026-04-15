package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体
 * 对应数据库表: product
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 所属匠人ID
     */
    @Column(name = "artisan_id", nullable = false)
    private Long artisanId;

    /**
     * 分类ID
     */
    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    /**
     * 商品名称
     */
    @Column(nullable = false, length = 128)
    private String name;

    /**
     * 副标题/卖点
     */
    @Column(name = "sub_title", length = 255)
    private String subTitle;

    /**
     * 类型: 1-成品, 2-支持定制
     */
    @Builder.Default
    @Column(nullable = false)
    private Integer type = 1;

    /**
     * 主图轮播 JSON ["url1", "url2"]
     */
    @Column(name = "main_images", columnDefinition = "json")
    private String mainImages;

    /**
     * 详情页HTML
     */
    @Column(name = "detail_html", columnDefinition = "text")
    private String detailHtml;

    @Column(name = "material_json", length = 2000)
    private String materialJson;

    @Column(length = 64)
    private String style;

    @Column(name = "tags_json", length = 2000)
    private String tagsJson;

    /**
     * 展示最低价
     */
    @Builder.Default
    @Column(name = "price_min", precision = 10, scale = 2)
    private BigDecimal priceMin = BigDecimal.ZERO;

    /**
     * 状态: 0-下架, 1-上架, 2-审核中
     */
    @Builder.Default
    @Column(nullable = false)
    private Integer status = 1;

    /**
     * 销量
     */
    @Builder.Default
    @Column(name = "sales_count")
    private Integer salesCount = 0;

    /**
     * 库存(简化版本,实际应在SKU表)
     */
    @Builder.Default
    @Transient
    private Integer stock = 0;

    /**
     * 创建时间
     */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除
     */
    @Builder.Default
    @Column(name = "is_deleted")
    private Integer isDeleted = 0;

    // ============ 状态常量 ============
    public static final int STATUS_OFF = 0;
    public static final int STATUS_ON = 1;
    public static final int STATUS_PENDING = 2;
}
