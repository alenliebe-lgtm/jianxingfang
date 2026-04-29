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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final UserRepository userRepository;
    private final RequirementAccessService requirementAccessService;

    @GetMapping("/inbox")
    public ApiResponse<List<ChatService.ConversationSummaryDTO>> getInbox(
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(chatService.getInbox(user));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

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

    @GetMapping("/{requirementId}/messages")
    public ApiResponse<List<ChatService.ChatMessageDTO>> getMessages(
            @PathVariable Long requirementId,
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            CustomRequirement requirement = requirementAccessService.requireAccessibleRequirement(requirementId, user);

            Long targetArtisanId = resolveTargetArtisanId(user, requirement, artisanId, false);
            if (targetArtisanId == null) {
                return ApiResponse.success(Collections.emptyList());
            }

            return ApiResponse.success(chatService.getMessages(requirementId, targetArtisanId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{requirementId}/messages")
    public ApiResponse<ChatService.ChatMessageDTO> sendMessage(
            @PathVariable Long requirementId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, String> body) {
        try {
            User user = getCurrentUser(userDetails);
            Long userId = user.getId();

            CustomRequirement requirement = requirementAccessService.requireAccessibleRequirement(requirementId, user);
            Long requestedArtisanId = parseLong(body.get("artisanId"));
            Long targetArtisanId = resolveTargetArtisanId(user, requirement, requestedArtisanId, true);

            if (targetArtisanId == null) {
                return ApiResponse.error("该需求尚未分配匠人");
            }

            String type = body.getOrDefault("type", "text");
            ChatService.ChatMessageDTO message;
            if ("image".equals(type)) {
                message = chatService.sendImageMessage(requirementId, targetArtisanId, userId, body.get("imageUrl"));
            } else {
                message = chatService.sendTextMessage(requirementId, targetArtisanId, userId, body.get("content"));
            }
            return ApiResponse.success(message);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{requirementId}/read")
    public ApiResponse<Void> markAsRead(
            @PathVariable Long requirementId,
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            Long userId = user.getId();

            CustomRequirement requirement = requirementAccessService.requireAccessibleRequirement(requirementId, user);
            Long targetArtisanId = resolveTargetArtisanId(user, requirement, artisanId, false);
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

        if (requirement.getUserId().equals(user.getId())) {
            if (requestedArtisanId != null && assignedArtisanId != null && !assignedArtisanId.equals(requestedArtisanId)) {
                throw new RuntimeException("无权访问该需求");
            }
            if (strict && requestedArtisanId != null && assignedArtisanId == null) {
                throw new RuntimeException("无权访问该需求");
            }
            return requestedArtisanId != null ? requestedArtisanId : assignedArtisanId;
        }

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
