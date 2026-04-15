package com.craftsman.service;

import com.craftsman.entity.CommunityPost;
import com.craftsman.entity.PostLike;
import com.craftsman.entity.User;
import com.craftsman.repository.CommunityPostRepository;
import com.craftsman.repository.PostLikeRepository;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommunityPostService {

    public static final String AUDIT_PENDING = "PENDING";
    public static final String AUDIT_APPROVED = "APPROVED";
    public static final String AUDIT_REJECTED = "REJECTED";

    private final CommunityPostRepository communityPostRepository;
    private final UserRepository userRepository;
    private final PostLikeRepository postLikeRepository;
    private final ObjectMapper objectMapper;

    public List<CommunityPostDTO> getPosts(Long artisanId, Long viewerId, String viewerRole) {
        boolean isSelfArtisanView = "artisan".equals(viewerRole) && viewerId != null && viewerId.equals(artisanId);
        List<CommunityPost> posts;
        if (isSelfArtisanView) {
            posts = communityPostRepository.findByArtisanIdAndIsDeletedOrderByCreatedAtDesc(artisanId, 0);
        } else if (artisanId != null) {
            posts = communityPostRepository.findByArtisanIdAndIsDeletedAndAuditStatusOrderByCreatedAtDesc(
                    artisanId,
                    0,
                    AUDIT_APPROVED);
        } else {
            posts = communityPostRepository.findByIsDeletedAndAuditStatusOrderByCreatedAtDesc(0, AUDIT_APPROVED);
        }
        
        // 获取当前用户的点赞记录
        List<Long> likedPostIds = viewerId != null ? postLikeRepository.findPostIdsByUserId(viewerId) : List.of();
        
        return toDTOs(posts, likedPostIds);
    }

    public List<CommunityPostDTO> getPostsForAdmin(String status) {
        String normalizedStatus = normalizeAuditStatus(status);
        List<CommunityPost> posts = normalizedStatus == null
                ? communityPostRepository.findByIsDeletedOrderByCreatedAtDesc(0)
                : communityPostRepository.findByIsDeletedAndAuditStatusOrderByCreatedAtDesc(0, normalizedStatus);
        return toDTOs(posts, List.of());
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
                .auditStatus("admin".equals(role) ? AUDIT_APPROVED : AUDIT_PENDING)
                .build();

        post = communityPostRepository.save(post);
        User artisan = userRepository.findById(operatorId).orElse(null);
        return toDTO(post, artisan, null, false);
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

        if (!"admin".equals(role)) {
            post.setAuditStatus(AUDIT_PENDING);
            post.setAuditComment(null);
            post.setReviewedBy(null);
            post.setReviewedAt(null);
        }

        post = communityPostRepository.save(post);
        User artisan = userRepository.findById(post.getArtisanId()).orElse(null);
        return toDTO(post, artisan, null, false);
    }

    @Transactional
    public CommunityPostDTO reviewPost(Long postId, Long reviewerId, boolean approved, String comment) {
        CommunityPost post = getPostOrThrow(postId);
        post.setAuditStatus(approved ? AUDIT_APPROVED : AUDIT_REJECTED);
        post.setAuditComment(trimToNull(comment));
        post.setReviewedBy(reviewerId);
        post.setReviewedAt(LocalDateTime.now());
        post = communityPostRepository.save(post);

        User artisan = userRepository.findById(post.getArtisanId()).orElse(null);
        User reviewer = reviewerId == null ? null : userRepository.findById(reviewerId).orElse(null);
        return toDTO(post, artisan, reviewer, false);
    }

    @Transactional
    public void deletePost(Long postId, Long operatorId, String role) {
        CommunityPost post = getPostOrThrow(postId);
        assertCanManage(post, operatorId, role);
        post.setIsDeleted(1);
        communityPostRepository.save(post);
    }

    /**
     * 切换点赞状态（点赞/取消点赞）
     */
    @Transactional
    public boolean toggleLike(Long postId, Long userId) {
        CommunityPost post = getPostOrThrow(postId);
        
        // 检查是否已点赞
        var existingLike = postLikeRepository.findByUserIdAndPostId(userId, postId);
        
        if (existingLike.isPresent()) {
            // 取消点赞
            postLikeRepository.delete(existingLike.get());
            post.setLikesCount(Math.max(0, post.getLikesCount() - 1));
            communityPostRepository.save(post);
            return false; // 返回false表示未点赞
        } else {
            // 点赞
            postLikeRepository.save(PostLike.builder()
                    .userId(userId)
                    .postId(postId)
                    .build());
            post.setLikesCount(post.getLikesCount() + 1);
            communityPostRepository.save(post);
            return true; // 返回true表示已点赞
        }
    }

    /**
     * 获取用户对帖子的点赞状态
     */
    public boolean isLiked(Long postId, Long userId) {
        return postLikeRepository.findByUserIdAndPostId(userId, postId).isPresent();
    }

    private List<CommunityPostDTO> toDTOs(List<CommunityPost> posts, List<Long> likedPostIds) {
        if (posts.isEmpty()) {
            return List.of();
        }

        Map<Long, User> userMap = userRepository.findAllById(
                posts.stream()
                        .flatMap(post -> java.util.stream.Stream.of(post.getArtisanId(), post.getReviewedBy()))
                        .filter(id -> id != null)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(User::getId, user -> user));

        return posts.stream()
                .map(post -> toDTO(post, userMap.get(post.getArtisanId()), userMap.get(post.getReviewedBy()), 
                        likedPostIds.contains(post.getId())))
                .toList();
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

    private CommunityPostDTO toDTO(CommunityPost post, User artisan, User reviewer, boolean liked) {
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
                .auditStatus(post.getAuditStatus())
                .auditComment(post.getAuditComment())
                .reviewedByName(resolveDisplayName(reviewer))
                .reviewedAt(toEpoch(post.getReviewedAt()))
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

    private String normalizeAuditStatus(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return null;
        }
        String normalized = status.trim().toUpperCase();
        return switch (normalized) {
            case AUDIT_PENDING, AUDIT_APPROVED, AUDIT_REJECTED -> normalized;
            default -> throw new RuntimeException("Invalid audit status");
        };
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

    private Long toEpoch(LocalDateTime time) {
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
        private String auditStatus;
        private String auditComment;
        private String reviewedByName;
        private Long reviewedAt;
        private Long createdAt;
        private Boolean liked; // 当前用户是否已点赞
    }
}
