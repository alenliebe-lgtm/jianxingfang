package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.ChatService;
import com.craftsman.service.RequirementAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 聊天控制器
 * 处理定制需求中的消息收发
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final UserRepository userRepository;
    private final RequirementAccessService requirementAccessService;

    /**
     * 获取指定定制需求的会话列表
     * GET /api/chat/{requirementId}/conversations
     */
    @GetMapping("/{requirementId}/conversations")
    public ApiResponse<List<ChatService.ConversationDTO>> getConversations(
            @PathVariable Long requirementId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            requirementAccessService.requireAccessibleRequirement(requirementId, user);
            return ApiResponse.success(chatService.getConversations(requirementId, user));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取指定定制需求和匠人的聊天记录
     * GET /api/chat/{requirementId}/messages?artisanId=xxx
     */
    @GetMapping("/{requirementId}/messages")
    public ApiResponse<List<ChatService.ChatMessageDTO>> getMessages(
            @PathVariable Long requirementId,
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            CustomRequirement req = requirementAccessService.requireAccessibleRequirement(requirementId, user);

            Long targetArtisanId = resolveTargetArtisanId(user, req, artisanId, false);
            if (targetArtisanId == null) {
                return ApiResponse.success(Collections.emptyList());
            }

            return ApiResponse.success(chatService.getMessages(requirementId, targetArtisanId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 发送消息
     * POST /api/chat/{requirementId}/messages
     * body: { "type": "text", "content": "消息内容", "artisanId": "xxx" }
     * 或: { "type": "image", "imageUrl": "图片URL", "artisanId": "xxx" }
     */
    @PostMapping("/{requirementId}/messages")
    public ApiResponse<ChatService.ChatMessageDTO> sendMessage(
            @PathVariable Long requirementId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, String> body) {
        try {
            User user = getCurrentUser(userDetails);
            Long userId = user.getId();

            CustomRequirement req = requirementAccessService.requireAccessibleRequirement(requirementId, user);
            Long requestedArtisanId = parseLong(body.get("artisanId"));
            Long targetArtisanId = resolveTargetArtisanId(user, req, requestedArtisanId, true);

            if (targetArtisanId == null) {
                return ApiResponse.error("该需求尚未分配匠人");
            }

            String type = body.getOrDefault("type", "text");

            ChatService.ChatMessageDTO msg;
            if ("image".equals(type)) {
                msg = chatService.sendImageMessage(requirementId, targetArtisanId, userId, body.get("imageUrl"));
            } else {
                msg = chatService.sendTextMessage(requirementId, targetArtisanId, userId, body.get("content"));
            }
            return ApiResponse.success(msg);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 标记消息为已读
     * PUT /api/chat/{requirementId}/read?artisanId=xxx
     */
    @PutMapping("/{requirementId}/read")
    public ApiResponse<Void> markAsRead(@PathVariable Long requirementId,
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            Long userId = user.getId();

            CustomRequirement req = requirementAccessService.requireAccessibleRequirement(requirementId, user);
            Long targetArtisanId = resolveTargetArtisanId(user, req, artisanId, false);

            if (targetArtisanId != null) {
                chatService.markMessagesAsRead(requirementId, targetArtisanId, userId);
            }
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    private Long resolveTargetArtisanId(User user, CustomRequirement requirement, Long requestedArtisanId, boolean strict) {
        Long assignedArtisanId = requirement.getAssignedArtisanId();

        if (user.isArtisan()) {
            if (requestedArtisanId != null && !user.getId().equals(requestedArtisanId)) {
                throw new RuntimeException("无权访问该需求");
            }
            return user.getId();
        }

        if (user.isConsumer()) {
            if (requestedArtisanId != null && assignedArtisanId != null && !assignedArtisanId.equals(requestedArtisanId)) {
                throw new RuntimeException("无权访问该需求");
            }
            if (strict && requestedArtisanId != null && assignedArtisanId == null) {
                throw new RuntimeException("无权访问该需求");
            }
            return assignedArtisanId;
        }

        return requestedArtisanId != null ? requestedArtisanId : assignedArtisanId;
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw new RuntimeException("artisanId 参数非法");
        }
    }

}
