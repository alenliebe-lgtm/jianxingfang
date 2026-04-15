package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.AiRecommendService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiRecommendController {

    private final AiRecommendService aiRecommendService;
    private final UserRepository userRepository;

    @PostMapping("/recommend")
    public ApiResponse<AiRecommendService.RecommendResult> recommend(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody(required = false) Map<String, String> body) {
        try {
            Long userId = getCurrentUser(userDetails).getId();
            String requirement = body == null ? "" : body.getOrDefault("requirement", "");
            AiRecommendService.RecommendResult result = aiRecommendService.recommend(userId, requirement);
            return ApiResponse.success("推荐成功", result);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/views/{productId}")
    public ApiResponse<Void> recordView(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long productId) {
        try {
            aiRecommendService.recordProductView(getCurrentUser(userDetails).getId(), productId);
            return ApiResponse.success("已记录浏览行为", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/favorites")
    public ApiResponse<List<Long>> getFavorites(@AuthenticationPrincipal UserDetails userDetails) {
        try {
            return ApiResponse.success(aiRecommendService.getFavoriteProductIds(getCurrentUser(userDetails).getId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/favorites/{productId}")
    public ApiResponse<Void> addFavorite(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long productId) {
        try {
            aiRecommendService.addFavorite(getCurrentUser(userDetails).getId(), productId);
            return ApiResponse.success("已加入收藏", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/favorites/{productId}")
    public ApiResponse<Void> removeFavorite(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long productId) {
        try {
            aiRecommendService.removeFavorite(getCurrentUser(userDetails).getId(), productId);
            return ApiResponse.success("已取消收藏", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }
}
