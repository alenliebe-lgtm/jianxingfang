package com.craftsman.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".gif", ".webp");

    @Value("${app.upload.root-dir:uploads}")
    private String uploadRootDir;

    public List<StoredFileDTO> storeProductImages(List<MultipartFile> files) {
        return storeImages(files, "products");
    }

    public List<StoredFileDTO> storeCommunityImages(List<MultipartFile> files) {
        return storeImages(files, "community");
    }

    private List<StoredFileDTO> storeImages(List<MultipartFile> files, String category) {
        if (files == null || files.isEmpty()) {
            throw new RuntimeException("请先选择至少一张图片");
        }

        List<StoredFileDTO> storedFiles = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            storedFiles.add(storeImage(file, category));
        }

        if (storedFiles.isEmpty()) {
            throw new RuntimeException("未检测到可上传的图片文件");
        }
        return storedFiles;
    }

    private StoredFileDTO storeImage(MultipartFile file, String category) {
        validateImage(file);

        String extension = resolveExtension(file.getOriginalFilename());
        String datePath = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String fileName = UUID.randomUUID().toString().replace("-", "") + extension;

        Path root = Paths.get(uploadRootDir).toAbsolutePath().normalize();
        Path targetDir = root.resolve(category).resolve(datePath);
        Path targetFile = targetDir.resolve(fileName).normalize();

        try {
            Files.createDirectories(targetDir);
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("保存图片失败，请稍后重试");
        }

        String relativeUrl = "/uploads/" + category + "/" + datePath + "/" + fileName;
        return StoredFileDTO.builder()
                .fileName(fileName)
                .url(relativeUrl)
                .size(file.getSize())
                .contentType(file.getContentType())
                .build();
    }

    private void validateImage(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new RuntimeException("仅支持上传图片文件");
        }

        String extension = resolveExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new RuntimeException("仅支持 jpg、jpeg、png、gif、webp 格式图片");
        }
    }

    private String resolveExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new RuntimeException("图片文件缺少扩展名");
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class StoredFileDTO {
        private String fileName;
        private String url;
        private Long size;
        private String contentType;
    }
}
