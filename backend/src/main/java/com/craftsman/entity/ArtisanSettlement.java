package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 匠人结算实体
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "artisan_settlement")
public class ArtisanSettlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 结算单号
     */
    @Column(name = "settlement_no", nullable = false, length = 64, unique = true)
    private String settlementNo;

    /**
     * 匠人ID
     */
    @Column(name = "artisan_id", nullable = false)
    private Long artisanId;

    /**
     * 匠人名称
     */
    @Column(name = "artisan_name", nullable = false, length = 64)
    private String artisanName;

    /**
     * 结算金额
     */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    /**
     * 关联订单数
     */
    @Column(name = "order_count")
    private Integer orderCount;

    /**
     * 状态: PENDING(待处理)/PROCESSING(处理中)/COMPLETED(已完成)
     */
    @Column(nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    /**
     * 申请时间
     */
    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    /**
     * 完成时间
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /**
     * 备注
     */
    @Column(length = 255)
    private String remark;

    @PrePersist
    protected void onCreate() {
        if (appliedAt == null) {
            appliedAt = LocalDateTime.now();
        }
        if (settlementNo == null) {
            settlementNo = "S" + System.currentTimeMillis();
        }
    }

    // 状态常量
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_COMPLETED = "COMPLETED";
}
