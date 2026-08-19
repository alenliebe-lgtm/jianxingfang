package com.craftsman.service;

import com.craftsman.entity.ChatMessage;
import com.craftsman.entity.Conversation;
import com.craftsman.entity.User;
import com.craftsman.repository.ChatMessageRepository;
import com.craftsman.repository.ConversationRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;

/**
 * 会话服务：全局会话列表、未读计数、getOrCreate
 */
@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;

    /**
     * 获取或创建会话（upsert）。requirementId 可为 null。
     */
    @Transactional
    public Conversation getOrCreateConversation(Long consumerId, Long artisanId, Long requirementId) {
        if (consumerId == null || artisanId == null) {
            throw new RuntimeException("缺少会话双方用户ID");
        }
        if (consumerId.equals(artisanId)) {
            throw new RuntimeException("不能与自己创建会话");
        }
        Conversation existing = conversationRepository.findExact(consumerId, artisanId, requirementId);
        if (existing != null) {
            return existing;
        }
        Conversation conv = Conversation.builder()
                .consumerId(consumerId)
                .artisanId(artisanId)
                .requirementId(requirementId)
                .build();
        return conversationRepository.save(conv);
    }

    /**
     * 我的会话列表（带对方信息、未读数、最后消息预览/时间）
     */
    public List<ConversationDTO> listMyConversations(User currentUser) {
        boolean isArtisan = currentUser.isArtisan();
        List<Conversation> convs = isArtisan
                ? conversationRepository.findByArtisanIdOrderByLastMessageAtDesc(currentUser.getId())
                : conversationRepository.findByConsumerIdOrderByLastMessageAtDesc(currentUser.getId());
        if (convs.isEmpty()) {
            return List.of();
        }

        return convs.stream().map(conv -> {
            Long targetId = isArtisan ? conv.getConsumerId() : conv.getArtisanId();
            User target = userRepository.findById(targetId).orElse(null);
            Long unread = messageRepository.countUnreadInConversation(conv.getId(), currentUser.getId());

            return ConversationDTO.builder()
                    .id(conv.getId().toString())
                    .targetId(targetId.toString())
                    .targetName(target != null
                            ? (target.getNickname() != null && !target.getNickname().isBlank()
                                    ? target.getNickname() : target.getUsername())
                            : "未知用户")
                    .targetAvatar(target != null ? target.getAvatar() : null)
                    .targetRole(isArtisan ? "consumer" : "artisan")
                    .requirementId(conv.getRequirementId() != null ? conv.getRequirementId().toString() : null)
                    .lastMessagePreview(conv.getLastMessagePreview())
                    .lastMessageAt(conv.getLastMessageAt() != null
                            ? conv.getLastMessageAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            : null)
                    .unreadCount(unread != null ? unread : 0L)
                    .build();
        }).toList();
    }

    /**
     * 全局未读总数（导航红点）
     */
    public long getUnreadTotal(Long userId) {
        List<Long> ids = conversationRepository.findMyConversationIds(userId);
        if (ids.isEmpty()) {
            return 0;
        }
        Long total = messageRepository.countUnreadTotal(ids, userId);
        return total != null ? total : 0;
    }

    /**
     * 发消息后更新会话冗余字段
     */
    @Transactional
    public void touchConversation(Long conversationId, ChatMessage msg) {
        conversationRepository.findById(conversationId).ifPresent(conv -> {
            conv.setLastMessageId(msg.getId());
            String preview = msg.getContent();
            if (preview == null || preview.isBlank()) {
                preview = msg.getImageUrl() != null ? "[图片]" : msg.getType();
            }
            if (preview != null && preview.length() > 200) {
                preview = preview.substring(0, 200);
            }
            conv.setLastMessagePreview(preview);
            conv.setLastMessageAt(msg.getCreatedAt());
            conversationRepository.save(conv);
        });
    }

    /**
     * 校验当前用户是否属于该会话
     */
    public Conversation requireBelong(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getConsumerId().equals(userId) && !conv.getArtisanId().equals(userId)) {
            throw new RuntimeException("无权访问该会话");
        }
        return conv;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ConversationDTO {
        private String id;
        private String targetId;
        private String targetName;
        private String targetAvatar;
        private String targetRole;
        private String requirementId;
        private String lastMessagePreview;
        private Long lastMessageAt;
        private Long unreadCount;
    }
}