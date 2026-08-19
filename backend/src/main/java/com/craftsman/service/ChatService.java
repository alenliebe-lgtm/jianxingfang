package com.craftsman.service;

import com.craftsman.entity.ChatMessage;
import com.craftsman.entity.Conversation;
import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.ChatMessageRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;

/**
 * 聊天服务
 * 处理定制需求中的消息收发
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final com.craftsman.repository.CustomRequirementRepository requirementRepository;
    private final ConversationService conversationService;

    /**
     * 按 (需求, 匠人) 解析出对应会话，用于服务端内部生成的消息（系统通知、方案通知）。
     * 需求的下单人即会话买家，因此可由 requirementId 反查出 consumerId。
     *
     * 返回 null 的情况（调用方按“无会话”处理，消息仍落库但不挂会话）：
     * - 需求不存在，或缺少匠人；
     * - 游客需求：CustomController#submitVisitorRequest 用 userId=0 作哨兵值，
     *   0 不是真实用户，建会话会在列表里显示成“未知用户”的幽灵会话；
     * - 买家与匠人是同一人（会话双方不能相同）。
     * 数据库层异常不在此吞掉，否则当前事务会被标记为 rollback-only，
     * 导致后续消息保存在提交时报 UnexpectedRollbackException。
     */
    private Conversation resolveConversation(Long requirementId, Long artisanId) {
        if (requirementId == null || artisanId == null) {
            return null;
        }
        CustomRequirement req = requirementRepository.findById(requirementId).orElse(null);
        if (req == null || req.getUserId() == null || req.getUserId() <= 0L
                || req.getUserId().equals(artisanId)) {
            return null;
        }
        return conversationService.getOrCreateConversation(req.getUserId(), artisanId, requirementId);
    }

    /**
     * 发送文本消息
     */
    @Transactional
    public ChatMessageDTO sendTextMessage(Long requirementId, Long artisanId, Long senderId, String content) {
        Conversation conv = resolveConversation(requirementId, artisanId);
        ChatMessage msg = ChatMessage.builder()
                // 必须挂到会话上，否则前端按 conversationId 读取时永远查不到这条消息
                .conversationId(conv != null ? conv.getId() : null)
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_TEXT)
                .content(content)
                .build();
        msg = messageRepository.save(msg);
        if (conv != null) {
            conversationService.touchConversation(conv.getId(), msg);
        }
        return toDTO(msg);
    }

    /**
     * 发送图片消息
     *
     * 目前无调用方：服务端内部生成的消息暂时都是文本/方案通知。
     * 与 sendTextMessage 成对保留，供将来服务端主动推送图片（如自动发送样品图）使用，
     * 已包含正确的会话挂载逻辑，不要按“无调用即冗余”删除。
     */
    @Transactional
    public ChatMessageDTO sendImageMessage(Long requirementId, Long artisanId, Long senderId, String imageUrl) {
        Conversation conv = resolveConversation(requirementId, artisanId);
        ChatMessage msg = ChatMessage.builder()
                .conversationId(conv != null ? conv.getId() : null)
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_IMAGE)
                .imageUrl(imageUrl)
                .build();
        msg = messageRepository.save(msg);
        if (conv != null) {
            conversationService.touchConversation(conv.getId(), msg);
        }
        return toDTO(msg);
    }

    /**
     * 发送方案通知消息(内部调用)
     */
    @Transactional
    public void sendProposalNotification(Long requirementId, Long artisanId, Long senderId, Long proposalId,
            String title) {
        Conversation conv = resolveConversation(requirementId, artisanId);
        ChatMessage msg = ChatMessage.builder()
                .conversationId(conv != null ? conv.getId() : null)
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_PROPOSAL)
                .content("发送了设计方案: " + title)
                .proposalId(proposalId)
                .build();
        msg = messageRepository.save(msg);
        if (conv != null) {
            conversationService.touchConversation(conv.getId(), msg);
        }
    }

    // ========== 基于会话(conversation)的新接口 ==========

    private static final int FIRST_PAGE_SIZE = 50;

    /**
     * 会话消息：afterId 为空取最近 N 条（正序返回），非空取 id > afterId 的增量
     */
    public List<ChatMessageDTO> getConversationMessages(Long conversationId, Long afterId) {
        List<ChatMessage> messages;
        if (afterId == null) {
            Pageable pageable = PageRequest.of(0, FIRST_PAGE_SIZE);
            messages = messageRepository.findByConversationIdOrderByIdDesc(conversationId, pageable);
            // 倒序取最近 N 条后，正序返回
            java.util.Collections.reverse(messages);
        } else {
            messages = messageRepository.findByConversationIdAndIdGreaterThanOrderByIdAsc(conversationId, afterId);
        }
        return messages.stream().map(this::toDTO).toList();
    }

    /**
     * 基于会话发文本消息
     */
    @Transactional
    public ChatMessageDTO sendTextMessageByConversation(Long conversationId, Long senderId, String content,
            Long requirementId) {
        ChatMessage msg = ChatMessage.builder()
                .conversationId(conversationId)
                .requirementId(requirementId != null ? requirementId : 0L)
                .senderId(senderId)
                .type(ChatMessage.TYPE_TEXT)
                .content(content)
                .build();
        msg = messageRepository.save(msg);
        conversationService.touchConversation(conversationId, msg);
        return toDTO(msg);
    }

    /**
     * 基于会话发图片消息
     */
    @Transactional
    public ChatMessageDTO sendImageMessageByConversation(Long conversationId, Long senderId, String imageUrl,
            Long requirementId) {
        ChatMessage msg = ChatMessage.builder()
                .conversationId(conversationId)
                .requirementId(requirementId != null ? requirementId : 0L)
                .senderId(senderId)
                .type(ChatMessage.TYPE_IMAGE)
                .imageUrl(imageUrl)
                .build();
        msg = messageRepository.save(msg);
        conversationService.touchConversation(conversationId, msg);
        return toDTO(msg);
    }

    /**
     * 标记会话内对方消息为已读
     */
    @Transactional
    public void markConversationRead(Long conversationId, Long currentUserId) {
        messageRepository.markConversationRead(conversationId, currentUserId);
    }

    /**
     * 转换为DTO
     */
    private ChatMessageDTO toDTO(ChatMessage msg) {
        // 获取发送者信息
        String senderName = "未知用户";
        String senderAvatar = "";
        try {
            User sender = userRepository.findById(msg.getSenderId()).orElse(null);
            if (sender != null) {
                senderName = sender.getNickname() != null ? sender.getNickname() : sender.getUsername();
                senderAvatar = sender.getAvatar() != null ? sender.getAvatar() : "";
            }
        } catch (Exception ignored) {
        }

        return ChatMessageDTO.builder()
                .id(msg.getId().toString())
                .senderId(msg.getSenderId().toString())
                .senderName(senderName)
                .senderAvatar(senderAvatar)
                .type(msg.getType())
                .text(msg.getContent())
                .imageUrl(msg.getImageUrl())
                .proposalId(msg.getProposalId() != null ? msg.getProposalId().toString() : null)
                .timestamp(msg.getCreatedAt() != null
                        ? msg.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .isRead(msg.getIsRead() != null ? msg.getIsRead() : false)
                .build();
    }

    /**
     * 聊天消息DTO
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ChatMessageDTO {
        private String id;
        private String senderId;
        private String senderName;
        private String senderAvatar;
        private String type; // text / image / proposal
        private String text;
        private String imageUrl;
        private String proposalId;
        private Long timestamp;
        private Boolean isRead;
    }
}
