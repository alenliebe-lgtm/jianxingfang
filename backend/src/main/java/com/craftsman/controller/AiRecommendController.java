package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.AiRecommendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AI 推荐控制器
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiRecommendController {

    private final AiRecommendService aiRecommendService;

    /**
     * AI 推荐最佳匠人
     * POST /api/ai/recommend
     * 请求体: { "requirement": "需求描述" }
     */
    @PostMapping("/recommend")
    public ApiResponse<AiRecommendService.RecommendResult> recommend(@RequestBody Map<String, String> body) {
        String requirement = body.getOrDefault("requirement", "");
        if (requirement.isBlank()) {
            return ApiResponse.error("请输入您的需求描述");
        }

        try {
            AiRecommendService.RecommendResult result = aiRecommendService.recommend(requirement);
            return ApiResponse.success("推荐成功", result);
        } catch (Exception e) {
            return ApiResponse.error("AI 推荐服务暂时不可用: " + e.getMessage());
        }
    }
}
