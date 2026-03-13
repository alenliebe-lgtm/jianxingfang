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
 * 设计方案实体
 * 匠人针对定制需求提交的设计方案
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "design_proposal")
public class DesignProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 关联的定制需求ID
     */
    @Column(name = "requirement_id", nullable = false)
    private Long requirementId;

    /**
     * 匠人ID
     */
    @Column(name = "artisan_id", nullable = false)
    private Long artisanId;

    /**
     * 方案标题
     */
    @Column(nullable = false, length = 128)
    private String title;

    /**
     * 方案描述(工艺、材质等)
     */
    @Column(columnDefinition = "text")
    private String description;

    /**
     * 报价
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /**
     * 预估工期(天)
     */
    @Column(name = "estimated_days")
    private Integer estimatedDays;

    /**
     * 设计稿图片 JSON ["url1","url2"]
     */
    @Column(name = "design_images", columnDefinition = "json")
    private String designImages;

    /**
     * 状态: pending-待确认, accepted-已接受, rejected-已拒绝
     */
    @Builder.Default
    @Column(nullable = false, length = 16)
    private String status = STATUS_PENDING;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // 状态常量
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_REJECTED = "rejected";
}
