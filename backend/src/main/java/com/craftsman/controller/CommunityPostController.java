package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.CommunityPostService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class CommunityPostController {

    private final CommunityPostService communityPostService;
    private final UserRepository userRepository;

    @GetMapping
    public ApiResponse<List<CommunityPostService.CommunityPostDTO>> getPosts(
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User viewer = null;
        if (userDetails != null) {
            viewer = getCurrentUser(userDetails);
        }
        return ApiResponse.success(communityPostService.getPosts(
                artisanId,
                viewer != null ? viewer.getId() : null,
                viewer != null ? viewer.getRoleName() : null));
    }

    @PostMapping
    public ApiResponse<CommunityPostService.CommunityPostDTO> createPost(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(
                    communityPostService.createPost(user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ApiResponse<CommunityPostService.CommunityPostDTO> updatePost(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(
                    communityPostService.updatePost(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deletePost(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            communityPostService.deletePost(id, user.getId(), user.getRoleName());
            return ApiResponse.success("Post deleted");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 切换帖子点赞状态
     */
    @PostMapping("/{id}/like")
    public ApiResponse<Boolean> toggleLike(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            boolean liked = communityPostService.toggleLike(id, user.getId());
            return ApiResponse.success(liked);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 查询帖子点赞状态
     */
    @GetMapping("/{id}/like")
    public ApiResponse<Boolean> getLikeStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ApiResponse.success(false);
        }
        try {
            User user = getCurrentUser(userDetails);
            boolean liked = communityPostService.isLiked(id, user.getId());
            return ApiResponse.success(liked);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
