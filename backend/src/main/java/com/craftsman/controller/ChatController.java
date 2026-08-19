package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.Conversation;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.ChatService;
import com.craftsman.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 聊天控制器
 * 基于会话(conversation)的消息收发
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final ConversationService conversationService;
    private final UserRepository userRepository;

    /**
     * 我的全局会话列表
     * GET /api/chat/conversations
     */
    @GetMapping("/conversations")
    public ApiResponse<List<ConversationService.ConversationDTO>> getMyConversations(
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(conversationService.listMyConversations(user));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 全局未读消息总数（导航红点）
     * GET /api/chat/unread-total
     */
    @GetMapping("/unread-total")
    public ApiResponse<Long> getUnreadTotal(@AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(conversationService.getUnreadTotal(user.getId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取会话消息（首屏最近 N 条 / 增量 afterId）
     * GET /api/chat/conversations/{id}/messages?afterId=xxx
     */
    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<List<ChatService.ChatMessageDTO>> getConversationMessages(
            @PathVariable Long id,
            @RequestParam(required = false) Long afterId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            conversationService.requireBelong(id, user.getId());
            return ApiResponse.success(chatService.getConversationMessages(id, afterId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 发送会话消息
     * POST /api/chat/conversations/{id}/messages
     * body: { "type": "text"|"image", "content": "...", "imageUrl": "..." }
     */
    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<ChatService.ChatMessageDTO> sendConversationMessage(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> body) {
        try {
            User user = getCurrentUser(userDetails);
            Conversation conv = conversationService.requireBelong(id, user.getId());

            String type = String.valueOf(body.getOrDefault("type", "text"));
            ChatService.ChatMessageDTO msg;
            if ("image".equals(type)) {
                msg = chatService.sendImageMessageByConversation(id, user.getId(),
                        String.valueOf(body.get("imageUrl")), conv.getRequirementId());
            } else {
                msg = chatService.sendTextMessageByConversation(id, user.getId(),
                        String.valueOf(body.get("content")), conv.getRequirementId());
            }
            return ApiResponse.success(msg);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 标记会话已读
     * PUT /api/chat/conversations/{id}/read
     */
    @PutMapping("/conversations/{id}/read")
    public ApiResponse<Void> markConversationRead(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            conversationService.requireBelong(id, user.getId());
            chatService.markConversationRead(id, user.getId());
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取或创建会话（按需求进入聊天时调用）
     * POST /api/chat/conversations  body: { "artisanId": xxx, "requirementId": xxx }
     */
    @PostMapping("/conversations")
    public ApiResponse<ConversationService.ConversationDTO> getOrCreateConversation(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> body) {
        try {
            User user = getCurrentUser(userDetails);
            Long artisanId = parseLenient(String.valueOf(body.get("artisanId")));
            Long requirementId = parseLenient(String.valueOf(body.get("requirementId")));
            if (artisanId == null) {
                return ApiResponse.error("缺少匠人ID");
            }
            Long consumerId = user.isConsumer() ? user.getId() : parseLenient(String.valueOf(body.get("consumerId")));
            Long artisanIdFinal = user.isArtisan() ? user.getId() : artisanId;
            if (consumerId == null) {
                return ApiResponse.error("缺少买家ID");
            }
            Conversation conv = conversationService.getOrCreateConversation(consumerId, artisanIdFinal, requirementId);
            // 复用列表逻辑返回单条带对方信息的会话
            List<ConversationService.ConversationDTO> list = conversationService.listMyConversations(user);
            ConversationService.ConversationDTO dto = list.stream()
                    .filter(c -> c.getId().equals(conv.getId().toString())).findFirst().orElse(null);
            return ApiResponse.success(dto);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    /**
     * 宽松解析：null/"null"/空字符串 返回 null，不抛异常（用于 requirementId 等可空字段）
     */
    private Long parseLenient(String value) {
        if (value == null || value.isBlank() || "null".equals(value)) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

}
