package com.craftsman.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 系统用户实体
 * 对应数据库表: sys_user
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "sys_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 用户名
     */
    @Column(nullable = false, unique = true, length = 64)
    private String username;

    /**
     * 加密密码 (BCrypt)
     */
    @Column(nullable = false, length = 128)
    private String password;

    /**
     * 昵称
     */
    @Column(length = 64)
    private String nickname;

    /**
     * 手机号
     */
    @Column(unique = true, length = 20)
    private String mobile;

    /**
     * 头像URL
     */
    @Column(length = 255)
    private String avatar;

    /**
     * 角色: 0-管理员, 1-消费者, 2-手工艺人
     */
    @Builder.Default
    @Column(nullable = false)
    private Integer role = 1;

    /**
     * 状态: 0-禁用, 1-启用
     */
    @Builder.Default
    @Column(nullable = false)
    private Integer status = 1;

    /**
     * 创建时间
     */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除: 0-未删除, 1-已删除
     */
    @Builder.Default
    @Column(name = "is_deleted")
    private Integer isDeleted = 0;

    /**
     * 审核状态: 0-待审核, 1-已通过, 2-已拒绝
     */
    @Builder.Default
    @Column(name = "verify_status")
    private Integer verifyStatus = 1;

    /**
     * 擅长领域（匠人专属）
     */
    @Column(length = 255)
    private String skills;

    /**
     * 作品集链接（匠人专属）
     */
    @Column(length = 500)
    private String portfolio;

    /**
     * 个人简介（匠人专属）
     */
    @Column(length = 1000)
    private String bio;

    // ============ 角色常量 ============
    public static final int ROLE_ADMIN = 0;
    public static final int ROLE_CONSUMER = 1;
    public static final int ROLE_ARTISAN = 2;

    // ============ 状态常量 ============
    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    // ============ 审核状态常量 ============
    public static final int VERIFY_PENDING = 0;
    public static final int VERIFY_APPROVED = 1;
    public static final int VERIFY_REJECTED = 2;

    /**
     * 判断是否为管理员
     */
    public boolean isAdmin() {
        return ROLE_ADMIN == this.role;
    }

    /**
     * 判断是否为手工艺人
     */
    public boolean isArtisan() {
        return ROLE_ARTISAN == this.role;
    }

    /**
     * 判断是否为消费者
     */
    public boolean isConsumer() {
        return ROLE_CONSUMER == this.role;
    }

    /**
     * 获取角色名称
     */
    public String getRoleName() {
        return switch (this.role) {
            case ROLE_ADMIN -> "admin";
            case ROLE_ARTISAN -> "artisan";
            default -> "consumer";
        };
    }
}
