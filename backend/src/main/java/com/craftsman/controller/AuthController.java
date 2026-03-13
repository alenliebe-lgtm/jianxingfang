package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.dto.auth.*;
import com.craftsman.entity.User;
import com.craftsman.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 前台认证控制器
 * 消费者、手工艺人使用此接口
 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 用户登录
     * POST /api/auth/login
     */
    @PostMapping("/api/auth/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        try {
            LoginResponse response = authService.login(request);
            return ApiResponse.success("登录成功", response);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 消费者注册
     * POST /api/auth/register
     */
    @PostMapping("/api/auth/register")
    public ApiResponse<Object> register(@Valid @RequestBody RegisterRequest request) {
        try {
            User user = authService.registerConsumer(request);
            return ApiResponse.success("注册成功", new Object() {
                public final Long id = user.getId();
                public final String username = user.getUsername();
            });
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 匠人注册申请
     * POST /api/auth/register/artisan
     */
    @PostMapping("/api/auth/register/artisan")
    public ApiResponse<Object> registerArtisan(@Valid @RequestBody ArtisanRegisterRequest request) {
        try {
            User user = authService.registerArtisan(request);
            return ApiResponse.success("注册申请已提交，请等待审核", new Object() {
                public final Long id = user.getId();
                public final String message = "您的匠人入驻申请已提交，审核通过后将通过手机短信通知您。";
            });
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 已登录消费者申请成为匠人（资质审核入驻）
     * POST /api/user/apply-artisan
     */
    @PostMapping("/api/user/apply-artisan")
    public ApiResponse<Object> applyArtisan(
            @RequestBody java.util.Map<String, String> body,
            @org.springframework.security.core.annotation.AuthenticationPrincipal
            org.springframework.security.core.userdetails.UserDetails userDetails) {
        try {
            String skills = body.getOrDefault("skills", "");
            String portfolio = body.getOrDefault("portfolio", "");
            String bio = body.getOrDefault("bio", "");

            if (skills.isBlank() || portfolio.isBlank() || bio.isBlank()) {
                return ApiResponse.error("请完整填写擅长领域、作品集链接和个人简介");
            }

            User user = authService.applyForArtisan(userDetails.getUsername(), skills, portfolio, bio);
            return ApiResponse.success("入驻申请已提交，请等待管理员审核", new Object() {
                public final Long id = user.getId();
                public final String message = "您的手工艺人入驻申请已提交，审核通过后即可使用匠人功能。";
            });
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
