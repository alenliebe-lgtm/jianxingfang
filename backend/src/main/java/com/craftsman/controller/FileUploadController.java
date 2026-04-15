package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileUploadController {

    private final FileStorageService fileStorageService;
    private final UserRepository userRepository;

    @PostMapping("/products")
    public ApiResponse<List<FileStorageService.StoredFileDTO>> uploadProductImages(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestPart("files") List<MultipartFile> files) {
        return uploadImages(userDetails, files, true);
    }

    @PostMapping("/community")
    public ApiResponse<List<FileStorageService.StoredFileDTO>> uploadCommunityImages(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestPart("files") List<MultipartFile> files) {
        return uploadImages(userDetails, files, false);
    }

    private ApiResponse<List<FileStorageService.StoredFileDTO>> uploadImages(
            UserDetails userDetails,
            List<MultipartFile> files,
            boolean productImages) {
        try {
            User user = userRepository.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            // 匠人和管理员都可以上传图片
            if (!user.isArtisan() && !user.isAdmin()) {
                return ApiResponse.error("只有匠人或管理员才可以上传图片");
            }

            List<FileStorageService.StoredFileDTO> storedFiles = productImages
                    ? fileStorageService.storeProductImages(files)
                    : fileStorageService.storeCommunityImages(files);
            return ApiResponse.success("图片上传成功", storedFiles);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
