package com.craftsman.service;

import com.craftsman.entity.CommunityPost;
import com.craftsman.entity.User;
import com.craftsman.repository.CommunityPostRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CommunityPostService {

    private final CommunityPostRepository communityPostRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public List<CommunityPostDTO> getPosts(Long artisanId) {
        List<CommunityPost> posts = artisanId != null
                ? communityPostRepository.findByArtisanIdAndIsDeletedOrderByCreatedAtDesc(artisanId, 0)
                : communityPostRepository.findByIsDeletedOrderByCreatedAtDesc(0);

        Map<Long, User> artisanMap = userRepository.findAllById(
                posts.stream().map(CommunityPost::getArtisanId).distinct().toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, user -> user));

        return posts.stream()
                .map(post -> toDTO(post, artisanMap.get(post.getArtisanId())))
                .toList();
    }

    @Transactional
    public CommunityPostDTO createPost(Long operatorId, String role, Map<String, Object> data) {
        if (!"artisan".equals(role) && !"admin".equals(role)) {
            throw new RuntimeException("No permission to publish posts");
        }

        String type = normalizeType(stringValue(data.get("type")));
        String title = trimToNull(stringValue(data.get("title")));
        String content = trimToNull(stringValue(data.get("content")));
        if (title == null && content == null) {
            throw new RuntimeException("Title or content is required");
        }

        CommunityPost post = CommunityPost.builder()
                .artisanId(operatorId)
                .type(type)
                .title(title)
                .content(content != null ? content : title)
                .imagesJson(toJson(parseStringList(data.get("images"))))
                .tagsJson(toJson(parseStringList(data.get("tags"))))
                .price(parsePrice(data.get("price")))
                .build();

        post = communityPostRepository.save(post);
        User artisan = userRepository.findById(operatorId).orElse(null);
        return toDTO(post, artisan);
    }

    @Transactional
    public CommunityPostDTO updatePost(Long postId, Long operatorId, String role, Map<String, Object> data) {
        CommunityPost post = getPostOrThrow(postId);
        assertCanManage(post, operatorId, role);

        String type = normalizeType(stringValue(data.get("type")));
        String title = trimToNull(stringValue(data.get("title")));
        String content = trimToNull(stringValue(data.get("content")));
        if (title == null && content == null) {
            throw new RuntimeException("Title or content is required");
        }

        post.setType(type);
        post.setTitle(title);
        post.setContent(content != null ? content : title);
        post.setImagesJson(toJson(parseStringList(data.get("images"))));
        post.setTagsJson(toJson(parseStringList(data.get("tags"))));
        post.setPrice(parsePrice(data.get("price")));

        post = communityPostRepository.save(post);
        User artisan = userRepository.findById(post.getArtisanId()).orElse(null);
        return toDTO(post, artisan);
    }

    @Transactional
    public void deletePost(Long postId, Long operatorId, String role) {
        CommunityPost post = getPostOrThrow(postId);
        assertCanManage(post, operatorId, role);
        post.setIsDeleted(1);
        communityPostRepository.save(post);
    }

    private CommunityPost getPostOrThrow(Long postId) {
        CommunityPost post = communityPostRepository.findById(postId)
                .orElseThrow(() -> new RuntimeException("Post not found"));
        if (post.getIsDeleted() != null && post.getIsDeleted() == 1) {
            throw new RuntimeException("Post not found");
        }
        return post;
    }

    private void assertCanManage(CommunityPost post, Long operatorId, String role) {
        if ("admin".equals(role)) {
            return;
        }
        if (!"artisan".equals(role) || operatorId == null || !operatorId.equals(post.getArtisanId())) {
            throw new RuntimeException("No permission to manage this post");
        }
    }

    private CommunityPostDTO toDTO(CommunityPost post, User artisan) {
        return CommunityPostDTO.builder()
                .id(post.getId().toString())
                .artisanId(post.getArtisanId().toString())
                .artisanName(resolveDisplayName(artisan))
                .artisanAvatar(artisan != null ? artisan.getAvatar() : null)
                .type(post.getType())
                .title(post.getTitle())
                .content(post.getContent())
                .images(parseJsonList(post.getImagesJson()))
                .tags(parseJsonList(post.getTagsJson()))
                .price(post.getPrice())
                .likes(post.getLikesCount())
                .comments(post.getCommentsCount())
                .createdAt(toEpoch(post.getCreatedAt()))
                .build();
    }

    private String resolveDisplayName(User artisan) {
        if (artisan == null) {
            return "";
        }
        if (artisan.getNickname() != null && !artisan.getNickname().isBlank()) {
            return artisan.getNickname();
        }
        return artisan.getUsername();
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return "dynamic";
        }
        String normalized = type.trim().toLowerCase();
        if (!List.of("dynamic", "article", "course").contains(normalized)) {
            return "dynamic";
        }
        return normalized;
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private BigDecimal parsePrice(Object rawValue) {
        if (rawValue == null || rawValue.toString().isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(rawValue.toString().trim());
        } catch (Exception e) {
            throw new RuntimeException("Invalid price");
        }
    }

    private List<String> parseStringList(Object rawValue) {
        if (rawValue == null) {
            return List.of();
        }
        if (rawValue instanceof List<?> rawList) {
            return rawList.stream()
                    .map(item -> item == null ? null : item.toString().trim())
                    .filter(item -> item != null && !item.isBlank())
                    .toList();
        }
        String text = rawValue.toString().trim();
        if (text.isEmpty()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String token : text.split("[,，]")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                values.add(trimmed);
            }
        }
        return values;
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize post data");
        }
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private Long toEpoch(java.time.LocalDateTime time) {
        return time != null ? time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() : null;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommunityPostDTO {
        private String id;
        private String artisanId;
        private String artisanName;
        private String artisanAvatar;
        private String type;
        private String title;
        private String content;
        private List<String> images;
        private List<String> tags;
        private BigDecimal price;
        private Integer likes;
        private Integer comments;
        private Long createdAt;
    }
}
