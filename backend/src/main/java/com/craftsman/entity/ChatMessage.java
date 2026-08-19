package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 聊天消息实体
 * 用于定制需求的在线沟通
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "chat_message")
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 关联的会话ID（新消息必填，旧消息为 null 兼容）
     */
    @Column(name = "conversation_id")
    private Long conversationId;

    /**
     * 关联的定制需求ID
     */
    @Column(name = "requirement_id", nullable = false)
    private Long requirementId;

    /**
     * 发送者用户ID
     */
    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    /**
     * 相关的匠人ID (对话独立隔离维度)
     */
    @Column(name = "artisan_id")
    private Long artisanId;

    /**
     * 消息类型: text-文本, image-图片, proposal-方案通知
     */
    @Builder.Default
    @Column(nullable = false, length = 16)
    private String type = "text";

    /**
     * 消息内容(文本消息)
     */
    @Column(columnDefinition = "text")
    private String content;

    /**
     * 图片URL(图片消息)
     */
    @Column(name = "image_url", length = 512)
    private String imageUrl;

    /**
     * 消息是否已被阅读
     */
    @Builder.Default
    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    /**
     * 关联的方案ID(方案通知消息)
     */
    @Column(name = "proposal_id")
    private Long proposalId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // 消息类型常量
    public static final String TYPE_TEXT = "text";
    public static final String TYPE_IMAGE = "image";
    public static final String TYPE_PROPOSAL = "proposal";
}
