package com.craftsman.service;

import com.craftsman.entity.ChatMessage;

import com.craftsman.entity.User;
import com.craftsman.repository.ChatMessageRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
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

    /**
     * 获取指定匠人的聊天记录
     */
    public List<ChatMessageDTO> getMessages(Long requirementId, Long artisanId) {
        List<ChatMessage> messages = messageRepository.findByRequirementIdAndArtisanIdOrderByCreatedAtAsc(requirementId,
                artisanId);
        return messages.stream().map(this::toDTO).toList();
    }

    /**
     * 发送文本消息
     */
    @Transactional
    public ChatMessageDTO sendTextMessage(Long requirementId, Long artisanId, Long senderId, String content) {
        ChatMessage msg = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_TEXT)
                .content(content)
                .build();
        return toDTO(messageRepository.save(msg));
    }

    /**
     * 发送图片消息
     */
    @Transactional
    public ChatMessageDTO sendImageMessage(Long requirementId, Long artisanId, Long senderId, String imageUrl) {
        ChatMessage msg = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_IMAGE)
                .imageUrl(imageUrl)
                .build();
        return toDTO(messageRepository.save(msg));
    }

    /**
     * 发送方案通知消息(内部调用)
     */
    @Transactional
    public void sendProposalNotification(Long requirementId, Long artisanId, Long senderId, Long proposalId,
            String title) {
        ChatMessage msg = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_PROPOSAL)
                .content("发送了设计方案: " + title)
                .proposalId(proposalId)
                .build();
        messageRepository.save(msg);
    }

    /**
     * 将消息标记为已读
     */
    @Transactional
    public void markMessagesAsRead(Long requirementId, Long artisanId, Long currentUserId) {
        messageRepository.markMessagesAsRead(requirementId, artisanId, currentUserId);
    }

    /**
     * 获取聊天的会话列表
     */
    public List<ConversationDTO> getConversations(Long requirementId, User currentUser) {
        com.craftsman.entity.CustomRequirement req = requirementRepository.findById(requirementId).orElse(null);
        if (req == null)
            return List.of();

        if (currentUser.getId().equals(req.getAssignedArtisanId())) {
            // 我是这个需求的被派单匠人 -> 目标是买家
            User consumer = userRepository.findById(req.getUserId()).orElse(null);
            if (consumer == null)
                return List.of();
            return List.of(ConversationDTO.builder()
                    .artisanId(currentUser.getId().toString())
                    .targetId(consumer.getId().toString())
                    .targetName(consumer.getNickname() != null ? consumer.getNickname() : consumer.getUsername())
                    .targetAvatar(consumer.getAvatar())
                    .targetRole("consumer")
                    .build());
        } else if (currentUser.getId().equals(req.getUserId())) {
            // 我是这个需求的买家 -> 目标是匠人
            List<Long> artisanIds = messageRepository.findDistinctArtisanIdByRequirementId(requirementId);
            return artisanIds.stream().map(aid -> {
                User artisan = userRepository.findById(aid).orElse(null);
                if (artisan == null)
                    return null;
                return ConversationDTO.builder()
                        .artisanId(aid.toString())
                        .targetId(artisan.getId().toString())
                        .targetName(artisan.getNickname() != null ? artisan.getNickname() : artisan.getUsername())
                        .targetAvatar(artisan.getAvatar())
                        .targetRole("artisan")
                        .build();
            }).filter(java.util.Objects::nonNull).toList();
        } else {
            return List.of();
        }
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

    /**
     * 聊天会话DTO
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ConversationDTO {
        private String artisanId;
        private String targetId;
        private String targetName;
        private String targetAvatar;
        private String targetRole;
    }
}
