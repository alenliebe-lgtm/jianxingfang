package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 标签管理控制器(后台管理)
 */
@RestController
@RequestMapping("/api/admin/tags")
@RequiredArgsConstructor
public class TagAdminController {

    private final TagService tagService;

    /**
     * 获取所有标签列表
     */
    @GetMapping
    public ApiResponse<List<TagService.TagDTO>> getAllTags() {
        return ApiResponse.success(tagService.getAllTags());
    }

    /**
     * 分页获取标签
     */
    @GetMapping("/page")
    public ApiResponse<Page<TagService.TagDTO>> getTagsPage(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(tagService.getTagsPage(keyword, status, page, size));
    }

    /**
     * 创建标签
     */
    @PostMapping
    public ApiResponse<TagService.TagDTO> createTag(@RequestBody TagService.TagRequest request) {
        try {
            TagService.TagDTO tag = tagService.createTag(request);
            return ApiResponse.success("标签创建成功", tag);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新标签
     */
    @PutMapping("/{id}")
    public ApiResponse<TagService.TagDTO> updateTag(
            @PathVariable Long id,
            @RequestBody TagService.TagRequest request) {
        try {
            TagService.TagDTO tag = tagService.updateTag(id, request);
            return ApiResponse.success("标签更新成功", tag);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 删除标签
     */
    @DeleteMapping("/{id}")
    public ApiResponse<String> deleteTag(@PathVariable Long id) {
        try {
            tagService.deleteTag(id);
            return ApiResponse.success("标签已删除");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 合并标签
     */
    @PostMapping("/merge")
    public ApiResponse<TagService.TagDTO> mergeTags(@RequestBody Map<String, Object> body) {
        try {
            Long targetId = Long.valueOf(body.get("targetId").toString());
            @SuppressWarnings("unchecked")
            List<Integer> sourceIds = (List<Integer>) body.get("sourceIds");
            List<Long> sourceLongIds = sourceIds.stream()
                    .map(Integer::longValue)
                    .toList();
            TagService.TagDTO tag = tagService.mergeTags(targetId, sourceLongIds);
            return ApiResponse.success("标签合并成功", tag);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新标签状态
     */
    @PutMapping("/{id}/status")
    public ApiResponse<String> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        try {
            Integer status = body.get("status");
            tagService.updateStatus(id, status);
            return ApiResponse.success(status == 1 ? "标签已启用" : "标签已禁用");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
