package com.craftsman.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传服务：图片存本地磁盘，按日期分目录，返回可访问 URL
 */
@Slf4j
@Service
public class UploadService {

    @Value("${app.upload.dir:/opt/craftsman/uploads}")
    private String uploadDir;

    @Value("${app.upload.url-prefix:/uploads}")
    private String urlPrefix;

    @Value("${spring.servlet.multipart.max-file-size:5MB}")
    private org.springframework.util.unit.DataSize maxFileSize;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final long MAX_BYTES = 5 * 1024 * 1024;

    @PostConstruct
    void init() {
        // 解析为绝对路径，避免 transferTo 按 Tomcat 工作目录解析相对路径
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.uploadPath = base;
        try {
            Files.createDirectories(base);
        } catch (IOException e) {
            throw new RuntimeException("无法创建上传目录: " + base, e);
        }
    }

    private Path uploadPath;

    /**
     * 保存图片，返回可访问 URL（如 /uploads/2026/07/xxx.jpg）
     */
    public String uploadImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("上传文件为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new RuntimeException("图片大小不能超过5MB");
        }

        String originalName = file.getOriginalFilename();
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new RuntimeException("仅支持 jpg/jpeg/png/webp/gif 格式");
        }

        String monthDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        Path dirPath = uploadPath.resolve(monthDir);
        Files.createDirectories(dirPath);

        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = dirPath.resolve(fileName);
        // 用输入流写入，避免 transferTo 对相对路径的 Tomcat 工作目录解析问题
        try (java.io.InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        }

        String url = urlPrefix + "/" + monthDir + "/" + fileName;
        log.info("图片上传成功: {} ({}bytes)", url, file.getSize());
        return url;
    }

    private String extractExtension(String name) {
        if (name == null || !name.contains(".")) {
            return "";
        }
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase();
    }
}