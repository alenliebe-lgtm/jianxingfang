package com.craftsman.service;

import com.craftsman.dto.auth.*;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;

/**
 * 认证服务
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;

    /**
     * 用户登录(前台)
     */
    public LoginResponse login(LoginRequest request) {
        // 认证用户
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (AuthenticationException e) {
            throw new RuntimeException("用户名或密码错误");
        }

        // 获取用户信息
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 检查是否为管理员(管理员不能从前台登录)
        if (user.isAdmin()) {
            throw new RuntimeException("请使用管理后台登录");
        }

        // 检查匠人审核状态
        if (user.isArtisan() && user.getVerifyStatus() != null) {
            if (user.getVerifyStatus() == User.VERIFY_PENDING) {
                throw new RuntimeException("您的匠人入驻申请正在审核中，请耐心等待");
            }
            if (user.getVerifyStatus() == User.VERIFY_REJECTED) {
                throw new RuntimeException("您的匠人入驻申请已被拒绝，请联系客服");
            }
        }

        // 生成Token
        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRoleName());

        // 构建响应
        return buildLoginResponse(token, user);
    }

    /**
     * 管理员登录(后台)
     */
    public LoginResponse adminLogin(LoginRequest request) {
        // 认证用户
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (AuthenticationException e) {
            throw new RuntimeException("用户名或密码错误");
        }

        // 获取用户信息
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 检查是否为管理员
        if (!user.isAdmin()) {
            throw new RuntimeException("非管理员账号");
        }

        // 生成Token
        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRoleName());

        // 构建响应
        return buildLoginResponse(token, user);
    }

    /**
     * 消费者注册
     */
    @Transactional
    public User registerConsumer(RegisterRequest request) {
        // 检查用户名是否存在
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("用户名已存在");
        }

        // 检查手机号是否存在
        if (userRepository.existsByMobile(request.getMobile())) {
            throw new RuntimeException("手机号已被注册");
        }

        // 创建用户
        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .mobile(request.getMobile())
                .nickname(request.getNickname() != null ? request.getNickname() : request.getUsername())
                .role(User.ROLE_CONSUMER)
                .status(User.STATUS_ENABLED)
                .avatar("https://ui-avatars.com/api/?name=" + request.getUsername() + "&background=random")
                .build();

        return userRepository.save(user);
    }

    /**
     * 匠人注册申请
     */
    @Transactional
    public User registerArtisan(ArtisanRegisterRequest request) {
        // 检查用户名是否存在
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("用户名已存在");
        }

        // 检查手机号是否存在
        if (userRepository.existsByMobile(request.getMobile())) {
            throw new RuntimeException("手机号已被注册");
        }

        // 创建匠人账号(待审核状态)
        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .mobile(request.getMobile())
                .nickname(request.getUsername())
                .role(User.ROLE_ARTISAN)
                .status(User.STATUS_DISABLED) // 未审核前禁用
                .verifyStatus(User.VERIFY_PENDING) // 待审核
                .skills(request.getSkills())
                .portfolio(request.getPortfolio())
                .bio(request.getBio())
                .avatar("https://ui-avatars.com/api/?name=" + request.getUsername() + "&background=random")
                .build();

        return userRepository.save(user);
    }

    /**
     * 构建登录响应
     */
    private LoginResponse buildLoginResponse(String token, User user) {
        return LoginResponse.builder()
                .token(token)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId().toString())
                        .name(user.getNickname() != null ? user.getNickname() : user.getUsername())
                        .avatar(user.getAvatar())
                        .role(mapRole(user.getRole()))
                        .status(user.getStatus() == User.STATUS_ENABLED ? "active" : "banned")
                        .joinDate(user.getCreatedAt() != null
                                ? user.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                : System.currentTimeMillis())
                        .build())
                .build();
    }

    /**
     * 将数据库角色映射为前端角色名
     */
    private String mapRole(Integer role) {
        return switch (role) {
            case User.ROLE_ADMIN -> "admin";
            case User.ROLE_ARTISAN -> "artisan";
            default -> "user";
        };
    }

    /**
     * 已登录消费者申请成为匠人
     */
    @Transactional
    public User applyForArtisan(String username, String skills, String portfolio, String bio) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (user.isArtisan()) {
            throw new RuntimeException("您已经是手工艺人身份");
        }
        if (user.isAdmin()) {
            throw new RuntimeException("管理员不可申请匠人入驻");
        }

        // 升级角色为匠人，设置为待审核&禁用状态
        user.setRole(User.ROLE_ARTISAN);
        user.setVerifyStatus(User.VERIFY_PENDING);
        user.setStatus(User.STATUS_DISABLED);
        user.setSkills(skills);
        user.setPortfolio(portfolio);
        user.setBio(bio);

        return userRepository.save(user);
    }
}
