package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    /**
     * 获取热门匠人
     * GET /api/users/artisans/popular
     */
    @GetMapping("/artisans/popular")
    public ApiResponse<List<PopularArtisanDTO>> getPopularArtisans() {
        List<User> artisans = userRepository.findPopularArtisans(User.ROLE_ARTISAN, PageRequest.of(0, 10));

        List<PopularArtisanDTO> dtos = artisans.stream().map(user -> PopularArtisanDTO.builder()
                .id(user.getId().toString())
                .name(user.getNickname() != null ? user.getNickname() : user.getUsername())
                .avatar(user.getAvatar())
                .title("资深匠人") // 简化
                .skills(List.of("手工", "定制"))
                .followerCount(1000 + (int) (Math.random() * 5000))
                .build()).toList();

        return ApiResponse.success(dtos);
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
}
