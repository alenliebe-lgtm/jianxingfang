package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.AdService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 广告位公开接口控制器(前端展示)
 */
@RestController
@RequestMapping("/api/ads")
@RequiredArgsConstructor
public class AdController {

    private final AdService adService;

    /**
     * 根据位置编码获取广告内容
     * GET /api/ads/position/{positionCode}
     * 
     * 常用位置编码:
     * - HOME_BANNER: 首页轮播图
     * - HOME_RECOMMEND: 首页推荐位
     * - CATEGORY_TOP: 分类页顶部广告
     */
    @GetMapping("/position/{positionCode}")
    public ApiResponse<List<AdService.AdContentDTO>> getAdContentsByCode(
            @PathVariable String positionCode) {
        try {
            List<AdService.AdContentDTO> contents = adService.getAdContentsByCode(positionCode);
            return ApiResponse.success(contents);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取所有启用的广告位
     * GET /api/ads/positions
     */
    @GetMapping("/positions")
    public ApiResponse<List<AdService.AdPositionDTO>> getEnabledPositions() {
        try {
            List<AdService.AdPositionDTO> positions = adService.getEnabledPositions();
            return ApiResponse.success(positions);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 批量获取多个广告位的内容
     * POST /api/ads/batch
     * Body: ["HOME_BANNER", "HOME_RECOMMEND"]
     */
    @PostMapping("/batch")
    public ApiResponse<java.util.Map<String, List<AdService.AdContentDTO>>> getAdContentsBatch(
            @RequestBody List<String> positionCodes) {
        try {
            java.util.Map<String, List<AdService.AdContentDTO>> result = new java.util.HashMap<>();
            for (String code : positionCodes) {
                result.put(code, adService.getAdContentsByCode(code));
            }
            return ApiResponse.success(result);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
