package com.craftsman.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 匠人注册申请请求DTO
 */
@Data
public class ArtisanRegisterRequest {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String mobile;

    /**
     * 擅长领域
     */
    @NotBlank(message = "请填写擅长领域")
    private String skills;

    /**
     * 作品集链接
     */
    @NotBlank(message = "请提供作品集链接")
    private String portfolio;

    /**
     * 个人简介
     */
    @NotBlank(message = "请填写个人简介")
    private String bio;
}
