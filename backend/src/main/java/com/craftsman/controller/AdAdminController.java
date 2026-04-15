package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.AdService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 广告位管理控制器(后台管理)
 */
@RestController
@RequestMapping("/api/admin/ads")
@RequiredArgsConstructor
public class AdAdminController {

    private final AdService adService;

    // ============ 广告位管理 ============

    /**
     * 分页获取广告位列表
     * GET /api/admin/ads/positions?keyword=首页&page=0&size=10
     */
    @GetMapping("/positions")
    public ApiResponse<Page<AdService.AdPositionDTO>> getPositions(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            Page<AdService.AdPositionDTO> positions = adService.getPositionsPage(keyword, page, size);
            return ApiResponse.success(positions);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取广告位详情
     * GET /api/admin/ads/positions/{id}
     */
    @GetMapping("/positions/{id}")
    public ApiResponse<AdService.AdPositionDTO> getPositionById(@PathVariable Long id) {
        AdService.AdPositionDTO position = adService.getPositionById(id);
        if (position == null) {
            return ApiResponse.notFound("广告位不存在");
        }
        return ApiResponse.success(position);
    }

    /**
     * 创建广告位
     * POST /api/admin/ads/positions
     */
    @PostMapping("/positions")
    public ApiResponse<AdService.AdPositionDTO> createPosition(
            @RequestBody AdService.AdPositionRequest request) {
        try {
            AdService.AdPositionDTO position = adService.savePosition(request);
            return ApiResponse.success("广告位创建成功", position);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新广告位
     * PUT /api/admin/ads/positions/{id}
     */
    @PutMapping("/positions/{id}")
    public ApiResponse<AdService.AdPositionDTO> updatePosition(
            @PathVariable Long id,
            @RequestBody AdService.AdPositionRequest request) {
        try {
            request.setId(id);
            AdService.AdPositionDTO position = adService.savePosition(request);
            return ApiResponse.success("广告位更新成功", position);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 删除广告位
     * DELETE /api/admin/ads/positions/{id}
     */
    @DeleteMapping("/positions/{id}")
    public ApiResponse<String> deletePosition(@PathVariable Long id) {
        try {
            adService.deletePosition(id);
            return ApiResponse.success("广告位已删除");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新广告位状态
     * PUT /api/admin/ads/positions/{id}/status
     */
    @PutMapping("/positions/{id}/status")
    public ApiResponse<String> updatePositionStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        try {
            Integer status = body.get("status");
            adService.updatePositionStatus(id, status);
            return ApiResponse.success("广告位状态已更新");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // ============ 广告内容管理 ============

    /**
     * 分页获取广告内容列表
     * GET /api/admin/ads/contents?positionId=1&status=1&keyword=春节&page=0&size=10
     */
    @GetMapping("/contents")
    public ApiResponse<Page<AdService.AdContentDTO>> getContents(
            @RequestParam(required = false) Long positionId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            Page<AdService.AdContentDTO> contents = adService.getContentsPage(
                    positionId, status, keyword, page, size);
            return ApiResponse.success(contents);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取广告位下的所有广告内容
     * GET /api/admin/ads/contents/by-position/{positionId}
     */
    @GetMapping("/contents/by-position/{positionId}")
    public ApiResponse<List<AdService.AdContentDTO>> getContentsByPositionId(
            @PathVariable Long positionId) {
        try {
            List<AdService.AdContentDTO> contents = adService.getContentsByPositionId(positionId);
            return ApiResponse.success(contents);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取广告内容详情
     * GET /api/admin/ads/contents/{id}
     */
    @GetMapping("/contents/{id}")
    public ApiResponse<AdService.AdContentDTO> getContentById(@PathVariable Long id) {
        AdService.AdContentDTO content = adService.getContentById(id);
        if (content == null) {
            return ApiResponse.notFound("广告内容不存在");
        }
        return ApiResponse.success(content);
    }

    /**
     * 创建广告内容
     * POST /api/admin/ads/contents
     */
    @PostMapping("/contents")
    public ApiResponse<AdService.AdContentDTO> createContent(
            @RequestBody AdService.AdContentRequest request) {
        try {
            AdService.AdContentDTO content = adService.saveContent(request);
            return ApiResponse.success("广告内容创建成功", content);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新广告内容
     * PUT /api/admin/ads/contents/{id}
     */
    @PutMapping("/contents/{id}")
    public ApiResponse<AdService.AdContentDTO> updateContent(
            @PathVariable Long id,
            @RequestBody AdService.AdContentRequest request) {
        try {
            request.setId(id);
            AdService.AdContentDTO content = adService.saveContent(request);
            return ApiResponse.success("广告内容更新成功", content);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 删除广告内容
     * DELETE /api/admin/ads/contents/{id}
     */
    @DeleteMapping("/contents/{id}")
    public ApiResponse<String> deleteContent(@PathVariable Long id) {
        try {
            adService.deleteContent(id);
            return ApiResponse.success("广告内容已删除");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新广告内容状态
     * PUT /api/admin/ads/contents/{id}/status
     */
    @PutMapping("/contents/{id}/status")
    public ApiResponse<String> updateContentStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        try {
            Integer status = body.get("status");
            adService.updateContentStatus(id, status);
            return ApiResponse.success("广告内容状态已更新");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
