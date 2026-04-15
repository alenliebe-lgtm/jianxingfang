package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资金流水实体
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "finance_transaction")
public class FinanceTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 关联订单ID
     */
    @Column(name = "order_id")
    private Long orderId;

    /**
     * 订单编号
     */
    @Column(name = "order_no", length = 64)
    private String orderNo;

    /**
     * 类型: ORDER_INCOME(订单收入)/SETTLEMENT_OUT(匠人结算)/PLATFORM_FEE(平台服务费)/REFUND(退款)
     */
    @Column(nullable = false, length = 32)
    private String type;

    /**
     * 金额
     */
    @Column(nullable = true, precision = 12, scale = 2)
    private BigDecimal amount;

    /**
     * 匠人ID(结算时)
     */
    @Column(name = "artisan_id")
    private Long artisanId;

    /**
     * 匠人名称
     */
    @Column(name = "artisan_name", length = 64)
    private String artisanName;

    /**
     * 备注
     */
    @Column(length = 255)
    private String remark;

    /**
     * 创建时间
     */
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // 交易类型常量
    public static final String TYPE_ORDER_INCOME = "ORDER_INCOME";
    public static final String TYPE_SETTLEMENT_OUT = "SETTLEMENT_OUT";
    public static final String TYPE_PLATFORM_FEE = "PLATFORM_FEE";
    public static final String TYPE_REFUND = "REFUND";
}
