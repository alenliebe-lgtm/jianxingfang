package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.entity.UserFollowArtisan;
import com.craftsman.repository.UserFollowArtisanRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final UserFollowArtisanRepository followRepository;

    @GetMapping("/artisans/popular")
    public ApiResponse<List<PopularArtisanDTO>> getPopularArtisans() {
        List<User> artisans = userRepository.findPopularArtisans(User.ROLE_ARTISAN, PageRequest.of(0, 10));

        List<PopularArtisanDTO> dtos = artisans.stream().map(user -> PopularArtisanDTO.builder()
                .id(user.getId().toString())
                .name(user.getNickname() != null ? user.getNickname() : user.getUsername())
                .avatar(user.getAvatar())
                .title("资深匠人")
                .skills(List.of("手工", "定制"))
                .followerCount(Math.toIntExact(followRepository.countByArtisanId(user.getId())))
                .build()).toList();

        return ApiResponse.success(dtos);
    }

    @GetMapping("/artisans/follows")
    public ApiResponse<List<Long>> getFollowedArtisanIds(@AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails);
        return ApiResponse.success(followRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(UserFollowArtisan::getArtisanId)
                .distinct()
                .toList());
    }

    @GetMapping("/artisans/{artisanId}/follow-status")
    public ApiResponse<FollowStatusDTO> getFollowStatus(
            @PathVariable Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails);
        requireArtisan(artisanId);
        return ApiResponse.success(buildFollowStatus(user.getId(), artisanId));
    }

    @PostMapping("/artisans/{artisanId}/follow")
    public ApiResponse<FollowStatusDTO> followArtisan(
            @PathVariable Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            User artisan = requireArtisan(artisanId);
            if (user.getId().equals(artisan.getId())) {
                return ApiResponse.error("不能关注自己");
            }
            if (!followRepository.existsByUserIdAndArtisanId(user.getId(), artisan.getId())) {
                followRepository.save(UserFollowArtisan.builder()
                        .userId(user.getId())
                        .artisanId(artisan.getId())
                        .build());
            }
            return ApiResponse.success("关注成功", buildFollowStatus(user.getId(), artisan.getId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/artisans/{artisanId}/follow")
    public ApiResponse<FollowStatusDTO> unfollowArtisan(
            @PathVariable Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            User artisan = requireArtisan(artisanId);
            followRepository.deleteByUserIdAndArtisanId(user.getId(), artisan.getId());
            return ApiResponse.success("已取消关注", buildFollowStatus(user.getId(), artisan.getId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private FollowStatusDTO buildFollowStatus(Long userId, Long artisanId) {
        return FollowStatusDTO.builder()
                .artisanId(artisanId.toString())
                .followed(followRepository.existsByUserIdAndArtisanId(userId, artisanId))
                .followerCount(Math.toIntExact(followRepository.countByArtisanId(artisanId)))
                .build();
    }

    private User requireArtisan(Long artisanId) {
        return userRepository.findById(artisanId)
                .filter(user -> user.getRole() == User.ROLE_ARTISAN && user.getIsDeleted() == 0)
                .orElseThrow(() -> new RuntimeException("匠人不存在"));
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class PopularArtisanDTO {
        private String id;
        private String name;
        private String avatar;
        private String title;
        private List<String> skills;
        private Integer followerCount;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class FollowStatusDTO {
        private String artisanId;
        private boolean followed;
        private Integer followerCount;
    }
}
