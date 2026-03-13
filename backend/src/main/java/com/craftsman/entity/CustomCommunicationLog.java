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

import java.time.LocalDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "custom_communication_log")
public class CustomCommunicationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "requirement_id")
    private Long requirementId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(name = "sender_role", length = 16)
    private String senderRole;

    @Builder.Default
    @Column(nullable = false, length = 16)
    private String type = "text";

    @Column(columnDefinition = "text")
    private String content;

    @Column(name = "attachment_urls", columnDefinition = "json")
    private String attachmentUrls;

    @Column(name = "confirmation_points", columnDefinition = "json")
    private String confirmationPoints;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
