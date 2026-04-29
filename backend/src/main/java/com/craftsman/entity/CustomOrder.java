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
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "custom_order")
public class CustomOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "requirement_id", nullable = false)
    private Long requirementId;

    @Column(name = "proposal_id")
    private Long proposalId;

    @Column(name = "buyer_id", nullable = false)
    private Long buyerId;

    @Column(name = "artisan_id", nullable = false)
    private Long artisanId;

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String stage = STAGE_COMMUNICATING;

    @Column(name = "sub_status", length = 64)
    private String subStatus;

    @Column(name = "confirmation_doc_url", length = 512)
    private String confirmationDocUrl;

    @Column(name = "confirmation_notes", columnDefinition = "text")
    private String confirmationNotes;

    @Builder.Default
    @Column(name = "confirm_buyer_signed", nullable = false)
    private Boolean confirmBuyerSigned = false;

    @Builder.Default
    @Column(name = "confirm_artisan_signed", nullable = false)
    private Boolean confirmArtisanSigned = false;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Builder.Default
    @Column(name = "qc_required", nullable = false)
    private Boolean qcRequired = false;

    @Builder.Default
    @Column(name = "qc_passed", nullable = false)
    private Boolean qcPassed = false;

    @Column(name = "producing_started_at")
    private LocalDateTime producingStartedAt;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "after_sale_until")
    private LocalDateTime afterSaleUntil;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public static final String STAGE_COMMUNICATING = "COMMUNICATING";
    public static final String STAGE_PRODUCING = "PRODUCING";
    public static final String STAGE_SHIPPED = "SHIPPED";
    public static final String STAGE_COMPLETED = "COMPLETED";
    public static final String SUB_STATUS_REFUND_REQUESTED = "REFUND_REQUESTED";
    public static final String SUB_STATUS_REFUNDED = "REFUNDED";
}
