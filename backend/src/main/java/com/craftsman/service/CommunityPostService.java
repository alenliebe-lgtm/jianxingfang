package com.craftsman.service;

import com.craftsman.entity.CommunityPost;
import com.craftsman.entity.PostLike;
import com.craftsman.entity.User;
import com.craftsman.entity.UserBlock;
import com.craftsman.repository.CommunityPostRepository;
import com.craftsman.repository.PostLikeRepository;
import com.craftsman.repository.UserBlockRepository;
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
    private final PostLikeRepository postLikeRepository;
    private final UserBlockRepository userBlockRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /**
     * 获取社区帖子列表
     *
     * @param artisanId   匿名时查全部；非匿名时只查该匠人
     * @param currentUserId 当前用户 ID，用于过滤其拉黑的匠人帖子；null 表示不过滤
     */
    public List<CommunityPostDTO> getPosts(Long artisanId, Long currentUserId) {
        List<CommunityPost> posts = artisanId != null
                ? communityPostRepository.findByArtisanIdAndIsDeletedOrderByCreatedAtDesc(artisanId, 0)
                : communityPostRepository.findByIsDeletedOrderByCreatedAtDesc(0);

        // 预取当前用户的拉黑列表与点赞记录（final 供下游 lambda 使用）
        final java.util.Set<Long> blockedSet;
        final java.util.Set<String> likedIds;
        if (currentUserId != null) {
            List<Long> blockedIds = userBlockRepository.findBlockedIdByBlockerId(currentUserId);
            blockedSet = blockedIds.isEmpty() ? java.util.Set.of() : new java.util.HashSet<>(blockedIds);
            likedIds = getLikedPostIds(currentUserId);
        } else {
            blockedSet = java.util.Set.of();
            likedIds = java.util.Set.of();
        }

        // 过滤当前用户拉黑的匠人帖子
        List<CommunityPost> filteredPosts = posts.stream()
                .filter(p -> !blockedSet.contains(p.getArtisanId()))
                .toList();

        Map<Long, User> artisanMap = userRepository.findAllById(
                filteredPosts.stream().map(CommunityPost::getArtisanId).distinct().toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, user -> user));

        return filteredPosts.stream()
                .map(post -> toDTO(post,
                        artisanMap.get(post.getArtisanId()),
                        likedIds.contains(post.getId().toString()),
                        blockedSet.contains(post.getArtisanId())))
                .toList();
    }

    /**
     * 点赞帖子（已点赞则取消，即 toggle）
     */
    @Transactional
    public boolean toggleLike(Long postId, Long userId) {
        CommunityPost post = getPostOrThrow(postId);
        PostLike existing = postLikeRepository.findByPostIdAndUserId(postId, userId);
        if (existing != null) {
            postLikeRepository.deleteByPostIdAndUserId(postId, userId);
            int next = Math.max(0, (post.getLikesCount() == null ? 0 : post.getLikesCount()) - 1);
            post.setLikesCount(next);
            communityPostRepository.save(post);
            return false;
        }
        postLikeRepository.save(PostLike.builder().postId(postId).userId(userId).build());
        int next = (post.getLikesCount() == null ? 0 : post.getLikesCount()) + 1;
        post.setLikesCount(next);
        communityPostRepository.save(post);
        return true;
    }

    /**
     * 当前用户是否已点赞该帖子
     */
    public boolean isLiked(Long postId, Long userId) {
        if (userId == null) {
            return false;
        }
        return postLikeRepository.findByPostIdAndUserId(postId, userId) != null;
    }

    /**
     * 当前用户点赞过的所有帖子 ID（用于批量标记得分状态）
     */
    public java.util.Set<String> getLikedPostIds(Long userId) {
        if (userId == null) {
            return java.util.Set.of();
        }
        return postLikeRepository.findPostIdByUserId(userId).stream()
                .map(String::valueOf)
                .collect(java.util.stream.Collectors.toSet());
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
        return toDTO(post, artisan, false, false);
    }

    private CommunityPostDTO toDTO(CommunityPost post, User artisan, boolean liked, boolean artisanBlocked) {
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
                .liked(liked)
                .artisanBlocked(artisanBlocked)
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
        private Boolean liked;
        private Boolean artisanBlocked;
        private Long createdAt;
    }
}
