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
 * 广告位实体
 * 对应数据库表: ad_position
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "ad_position")
public class AdPosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 位置编码(唯一标识)
     */
    @Column(name = "position_code", nullable = false, length = 50, unique = true)
    private String positionCode;

    /**
     * 位置名称
     */
    @Column(name = "position_name", nullable = false, length = 100)
    private String positionName;

    /**
     * 描述
     */
    @Column(length = 255)
    private String description;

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
}

