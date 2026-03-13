package com.craftsman.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "custom_production_log")
public class CustomProductionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "artisan_id", nullable = false)
    private Long artisanId;

    @Column(nullable = false, length = 64)
    private String node;

    @Column(columnDefinition = "text")
    private String detail;

    @Column(name = "hours_spent", precision = 6, scale = 2)
    private BigDecimal hoursSpent;

    @Column(name = "material_batch", length = 64)
    private String materialBatch;

    @Column(name = "media_urls", columnDefinition = "json")
    private String mediaUrls;

    @Builder.Default
    @Column(name = "qc_flag", nullable = false)
    private Boolean qcFlag = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
