package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 文件上传控制器
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final UploadService uploadService;

    /**
     * 上传图片
     * POST /api/upload/image  (multipart/form-data, field: file)
     * 返回 { url: "/uploads/2026/07/xxx.jpg" }
     */
    @PostMapping("/image")
    public ApiResponse<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        try {
            String url = uploadService.uploadImage(file);
            return ApiResponse.success("上传成功", Map.of("url", url));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}