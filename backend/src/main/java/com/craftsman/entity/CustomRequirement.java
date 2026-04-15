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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "custom_requirement")
public class CustomRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 128)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "budget_min", precision = 10, scale = 2)
    private BigDecimal budgetMin;

    @Column(name = "budget_max", precision = 10, scale = 2)
    private BigDecimal budgetMax;

    @Column(name = "expected_deadline")
    private LocalDate expectedDeadline;

    @Column(name = "ref_images", columnDefinition = "json")
    private String refImages;

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String status = "INIT";

    @Column(name = "visitor_info", length = 255)
    private String visitorInfo;

    @Column(name = "assigned_artisan_id")
    private Long assignedArtisanId;

    @Column(name = "invited_artisan_id")
    private Long invitedArtisanId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public static final String STATUS_INIT = "INIT";
    public static final String STATUS_ARTISAN_INVITED = "ARTISAN_INVITED";
    public static final String STATUS_COMMUNICATING = "COMMUNICATING";
    public static final String STATUS_LOCKED = "LOCKED";
    public static final String STATUS_PRODUCING = "PRODUCING";
    public static final String STATUS_SHIPPED = "SHIPPED";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";
}
