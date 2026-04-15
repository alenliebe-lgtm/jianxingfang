package com.craftsman.service;

import com.craftsman.entity.ChatMessage;
import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.ChatMessageRepository;
import com.craftsman.repository.CustomRequirementRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final CustomRequirementRepository requirementRepository;

    public List<ChatMessageDTO> getMessages(Long requirementId, Long artisanId) {
        List<ChatMessage> messages = messageRepository.findByRequirementIdAndArtisanIdOrderByCreatedAtAsc(requirementId, artisanId);
        return messages.stream().map(this::toDTO).toList();
    }

    public List<ConversationSummaryDTO> getInbox(User currentUser) {
        List<CustomRequirement> requirements = getAccessibleRequirements(currentUser);
        if (requirements.isEmpty()) {
            return List.of();
        }

        List<Long> requirementIds = requirements.stream().map(CustomRequirement::getId).toList();
        Map<Long, CustomRequirement> requirementMap = requirements.stream()
                .collect(Collectors.toMap(CustomRequirement::getId, item -> item));

        List<ChatMessage> messages = currentUser.isArtisan()
                ? messageRepository.findByRequirementIdInAndArtisanIdOrderByCreatedAtDesc(requirementIds, currentUser.getId())
                : messageRepository.findByRequirementIdInAndArtisanIdIsNotNullOrderByCreatedAtDesc(requirementIds);

        Map<String, ConversationAccumulator> grouped = new LinkedHashMap<>();
        for (ChatMessage message : messages) {
            if (message.getArtisanId() == null) {
                continue;
            }
            String key = buildConversationKey(message.getRequirementId(), message.getArtisanId());
            ConversationAccumulator current = grouped.get(key);
            if (current == null) {
                current = new ConversationAccumulator(requirementMap.get(message.getRequirementId()), message.getArtisanId());
            }
            grouped.put(key, current.include(message, currentUser.getId()));
        }

        for (CustomRequirement requirement : requirements) {
            if (requirement.getAssignedArtisanId() == null) {
                continue;
            }
            String key = buildConversationKey(requirement.getId(), requirement.getAssignedArtisanId());
            grouped.putIfAbsent(key, new ConversationAccumulator(requirement, requirement.getAssignedArtisanId()));
        }

        return grouped.values().stream()
                .map(accumulator -> toConversationSummary(accumulator, currentUser))
                .filter(Objects::nonNull)
                .sorted((left, right) -> {
                    Long rightTs = right.getLastMessageTimestamp();
                    Long leftTs = left.getLastMessageTimestamp();
                    if (rightTs == null && leftTs == null) {
                        return 0;
                    }
                    if (rightTs == null) {
                        return -1;
                    }
                    if (leftTs == null) {
                        return 1;
                    }
                    return Long.compare(rightTs, leftTs);
                })
                .toList();
    }

    @Transactional
    public ChatMessageDTO sendTextMessage(Long requirementId, Long artisanId, Long senderId, String content) {
        ChatMessage message = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_TEXT)
                .content(content)
                .build();
        return toDTO(messageRepository.save(message));
    }

    @Transactional
    public ChatMessageDTO sendImageMessage(Long requirementId, Long artisanId, Long senderId, String imageUrl) {
        ChatMessage message = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_IMAGE)
                .imageUrl(imageUrl)
                .build();
        return toDTO(messageRepository.save(message));
    }

    @Transactional
    public void sendProposalNotification(Long requirementId, Long artisanId, Long senderId, Long proposalId, String title) {
        ChatMessage message = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(senderId)
                .type(ChatMessage.TYPE_PROPOSAL)
                .content("发送了设计方案: " + title)
                .proposalId(proposalId)
                .build();
        messageRepository.save(message);
    }

    @Transactional
    public void markMessagesAsRead(Long requirementId, Long artisanId, Long currentUserId) {
        messageRepository.markMessagesAsRead(requirementId, artisanId, currentUserId);
    }

    public List<ConversationDTO> getConversations(Long requirementId, User currentUser) {
        return getInbox(currentUser).stream()
                .filter(summary -> Objects.equals(summary.getRequirementId(), String.valueOf(requirementId)))
                .map(summary -> ConversationDTO.builder()
                        .artisanId(summary.getArtisanId())
                        .targetId(summary.getTargetId())
                        .targetName(summary.getTargetName())
                        .targetAvatar(summary.getTargetAvatar())
                        .targetRole(summary.getTargetRole())
                        .requirementId(summary.getRequirementId())
                        .requirementTitle(summary.getRequirementTitle())
                        .requirementStatus(summary.getRequirementStatus())
                        .lastMessagePreview(summary.getLastMessagePreview())
                        .lastMessageTimestamp(summary.getLastMessageTimestamp())
                        .unreadCount(summary.getUnreadCount())
                        .build())
                .toList();
    }

    private ChatMessageDTO toDTO(ChatMessage message) {
        String senderName = "未知用户";
        String senderAvatar = "";
        try {
            User sender = userRepository.findById(message.getSenderId()).orElse(null);
            if (sender != null) {
                senderName = resolveDisplayName(sender);
                senderAvatar = sender.getAvatar() != null ? sender.getAvatar() : "";
            }
        } catch (Exception ignored) {
        }

        return ChatMessageDTO.builder()
                .id(message.getId().toString())
                .senderId(message.getSenderId().toString())
                .senderName(senderName)
                .senderAvatar(senderAvatar)
                .type(message.getType())
                .text(message.getContent())
                .imageUrl(message.getImageUrl())
                .proposalId(message.getProposalId() != null ? message.getProposalId().toString() : null)
                .timestamp(message.getCreatedAt() != null
                        ? message.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .isRead(message.getIsRead() != null ? message.getIsRead() : false)
                .build();
    }

    private List<CustomRequirement> getAccessibleRequirements(User currentUser) {
        if (currentUser.isAdmin()) {
            return requirementRepository.findAllByOrderByCreatedAtDesc();
        }
        if (currentUser.isArtisan()) {
            return requirementRepository.findByAssignedArtisanIdOrderByCreatedAtDesc(currentUser.getId());
        }
        if (currentUser.isConsumer()) {
            return requirementRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId());
        }
        return List.of();
    }

    private ConversationSummaryDTO toConversationSummary(ConversationAccumulator accumulator, User currentUser) {
        if (accumulator.requirement == null || accumulator.artisanId == null) {
            return null;
        }

        User target = currentUser.isArtisan()
                ? userRepository.findById(accumulator.requirement.getUserId()).orElse(null)
                : userRepository.findById(accumulator.artisanId).orElse(null);
        if (target == null) {
            return null;
        }

        Long lastTimestamp = accumulator.lastMessageTimestamp;
        if (lastTimestamp == null && accumulator.requirement.getCreatedAt() != null) {
            lastTimestamp = accumulator.requirement.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }

        return ConversationSummaryDTO.builder()
                .requirementId(accumulator.requirement.getId().toString())
                .requirementTitle(accumulator.requirement.getTitle())
                .requirementStatus(accumulator.requirement.getStatus())
                .artisanId(accumulator.artisanId.toString())
                .targetId(target.getId().toString())
                .targetName(resolveDisplayName(target))
                .targetAvatar(target.getAvatar())
                .targetRole(currentUser.isArtisan() ? "consumer" : "artisan")
                .lastMessagePreview(accumulator.lastMessagePreview != null ? accumulator.lastMessagePreview : "点击开始沟通")
                .lastMessageType(accumulator.lastMessageType)
                .lastMessageTimestamp(lastTimestamp)
                .unreadCount(accumulator.unreadCount)
                .build();
    }

    private String resolveDisplayName(User user) {
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return user.getUsername();
    }

    private String buildConversationKey(Long requirementId, Long artisanId) {
        return requirementId + ":" + artisanId;
    }

    private String buildPreview(ChatMessage message) {
        if (ChatMessage.TYPE_IMAGE.equals(message.getType())) {
            return "[图片]";
        }
        if (ChatMessage.TYPE_PROPOSAL.equals(message.getType())) {
            return message.getContent() != null && !message.getContent().isBlank()
                    ? message.getContent()
                    : "[方案]";
        }
        if (message.getContent() == null || message.getContent().isBlank()) {
            return "[新消息]";
        }
        return message.getContent();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ChatMessageDTO {
        private String id;
        private String senderId;
        private String senderName;
        private String senderAvatar;
        private String type;
        private String text;
        private String imageUrl;
        private String proposalId;
        private Long timestamp;
        private Boolean isRead;
    }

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
        private String requirementId;
        private String requirementTitle;
        private String requirementStatus;
        private String lastMessagePreview;
        private Long lastMessageTimestamp;
        private int unreadCount;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ConversationSummaryDTO {
        private String requirementId;
        private String requirementTitle;
        private String requirementStatus;
        private String artisanId;
        private String targetId;
        private String targetName;
        private String targetAvatar;
        private String targetRole;
        private String lastMessagePreview;
        private String lastMessageType;
        private Long lastMessageTimestamp;
        private int unreadCount;
    }

    private class ConversationAccumulator {
        private final CustomRequirement requirement;
        private final Long artisanId;
        private String lastMessagePreview;
        private String lastMessageType;
        private Long lastMessageTimestamp;
        private int unreadCount;

        private ConversationAccumulator(CustomRequirement requirement, Long artisanId) {
            this.requirement = requirement;
            this.artisanId = artisanId;
        }

        private ConversationAccumulator include(ChatMessage message, Long currentUserId) {
            if (lastMessageTimestamp == null) {
                lastMessagePreview = buildPreview(message);
                lastMessageType = message.getType();
                lastMessageTimestamp = message.getCreatedAt() != null
                        ? message.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : null;
            }
            if (!Objects.equals(message.getSenderId(), currentUserId) && !Boolean.TRUE.equals(message.getIsRead())) {
                unreadCount += 1;
            }
            return this;
        }
    }

    /**
     * 发送定制需求邀请通知给匠人
     */
    @Transactional
    public void sendRequirementInvitation(Long requirementId, Long artisanId, Long userId, String title, String description) {
        String invitationMessage = String.format(
                "[系统邀请] 您有一个新的定制需求邀请：\n\n" +
                "标题：%s\n" +
                "描述：%s\n\n" +
                "如果您愿意承接这个需求，请点击接受开始沟通；如果不合适，可以拒绝，系统会为您寻找其他匠人。",
                title, description.length() > 100 ? description.substring(0, 100) + "..." : description);

        ChatMessage message = ChatMessage.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .senderId(userId)
                .type("requirement_invitation")
                .content(invitationMessage)
                .isRead(false)
                .build();

        messageRepository.save(message);
    }
}