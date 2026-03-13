package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.ArtisanMatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 寻匠匹配控制器
 */
@RestController
@RequestMapping("/api/artisan")
@RequiredArgsConstructor
public class ArtisanMatchController {

    private final ArtisanMatchService artisanMatchService;

    /**
     * 本地规则匹配匠人
     * POST /api/artisan/match
     * 请求体: { "requirement": "我的需求描述" }
     */
    @PostMapping("/match")
    public ApiResponse<ArtisanMatchService.MatchResult> match(@RequestBody Map<String, String> body) {
        String requirement = body.getOrDefault("requirement", "");
        if (requirement.isBlank()) {
            return ApiResponse.error("请输入您的需求描述");
        }

        try {
            ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement);
            return ApiResponse.success("匹配完成", result);
        } catch (Exception e) {
            return ApiResponse.error("匹配服务暂时不可用: " + e.getMessage());
        }
    }
}
