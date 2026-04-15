package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 广告内容实体
 * 对应数据库表: ad_content
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "ad_content")
public class AdContent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 关联广告位ID
     */
    @Column(name = "position_id", nullable = false)
    private Long positionId;

    /**
     * 广告标题
     */
    @Column(nullable = false, length = 200)
    private String title;

    /**
     * 图片URL
     */
    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    /**
     * 跳转链接
     */
    @Column(name = "link_url", length = 500)
    private String linkUrl;

    /**
     * 链接类型: product/category/url
     */
    @Column(name = "link_type", length = 32)
    private String linkType;

    /**
     * 链接目标ID(如商品ID)
     */
    @Column(name = "link_target")
    private Long linkTarget;

    /**
     * 生效开始时间
     */
    @Column(name = "start_time")
    private LocalDateTime startTime;

    /**
     * 生效结束时间
     */
    @Column(name = "end_time")
    private LocalDateTime endTime;

    /**
     * 状态: 0-禁用, 1-启用
     */
    @Builder.Default
    @Column(nullable = false)
    private Integer status = 1;

    /**
     * 排序值
     */
    @Builder.Default
    @Column(name = "sort_order")
    private Integer sortOrder = 0;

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
     * 逻辑删除: 0-未删除, 1-已删除
     */
    @Builder.Default
    @Column(name = "is_deleted")
    private Integer isDeleted = 0;

    // ============ 状态常量 ============
    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    // ============ 链接类型常量 ============
    public static final String LINK_TYPE_PRODUCT = "product";
    public static final String LINK_TYPE_CATEGORY = "category";
    public static final String LINK_TYPE_URL = "url";
}

