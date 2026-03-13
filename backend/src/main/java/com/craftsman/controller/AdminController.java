package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.AdminService;
import com.craftsman.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理后台控制器
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final UserRepository userRepository;
    private final ProductService productService;

    /**
     * 获取平台统计数据
     * GET /api/admin/stats
     */
    @GetMapping("/stats")
    public ApiResponse<AdminService.AdminStatsDTO> getStats() {
        return ApiResponse.success(adminService.getStats());
    }

    /**
     * 获取用户列表
     * GET /api/admin/users
     */
    @GetMapping("/users")
    public ApiResponse<List<UserDTO>> getUsers() {
        List<User> users = userRepository.findByIsDeleted(0, PageRequest.of(0, 100)).getContent();
        List<UserDTO> dtos = users.stream().map(this::toUserDTO).toList();
        return ApiResponse.success(dtos);
    }

    /**
     * 更新用户状态
     * PUT /api/admin/users/{id}/status
     */
    @PutMapping("/users/{id}/status")
    public ApiResponse<String> updateUserStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        String status = body.get("status");
        user.setStatus("active".equals(status) ? User.STATUS_ENABLED : User.STATUS_DISABLED);
        userRepository.save(user);

        return ApiResponse.success("状态更新成功");
    }

    /**
     * 获取所有商品(含下架)
     * GET /api/admin/products
     */
    @GetMapping("/products")
    public ApiResponse<Page<ProductDTO>> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(productService.getAllProductsAdmin(page, size));
    }

    /**
     * 更新商品状态
     * PUT /api/admin/products/{id}/status
     */
    @PutMapping("/products/{id}/status")
    public ApiResponse<String> updateProductStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        productService.updateProductStatus(id, body.get("status"));
        return ApiResponse.success("商品状态更新成功");
    }

    /**
     * 获取待审核匠人
     * GET /api/admin/pending-artisans
     */
    @GetMapping("/pending-artisans")
    public ApiResponse<List<Map<String, Object>>> getPendingArtisans() {
        // 查询角色为匠人、审核状态为待审核、未删除的用户
        List<User> pending = userRepository.findByRoleAndVerifyStatusAndIsDeleted(
                User.ROLE_ARTISAN, User.VERIFY_PENDING, 0);
        List<Map<String, Object>> result = pending.stream().map(u -> {
            Map<String, Object> map = new java.util.HashMap<>();
            map.put("id", u.getId());
            map.put("name", u.getNickname() != null ? u.getNickname() : u.getUsername());
            map.put("skills", u.getSkills() != null ? u.getSkills() : "未填写");
            map.put("portfolio", u.getPortfolio() != null ? u.getPortfolio() : "");
            map.put("bio", u.getBio() != null ? u.getBio() : "");
            map.put("applyTime", u.getCreatedAt() != null
                    ? u.getCreatedAt().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : System.currentTimeMillis());
            return map;
        }).toList();
        return ApiResponse.success(result);
    }

    /**
     * 审核匠人
     * PUT /api/admin/artisans/{id}/verify
     */
    @PutMapping("/artisans/{id}/verify")
    public ApiResponse<String> verifyArtisan(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (approved) {
            // 审核通过：启用账号，设置审核状态为已通过
            user.setVerifyStatus(User.VERIFY_APPROVED);
            user.setStatus(User.STATUS_ENABLED);
        } else {
            // 审核拒绝：禁用账号，设置审核状态为已拒绝
            user.setVerifyStatus(User.VERIFY_REJECTED);
            user.setStatus(User.STATUS_DISABLED);
        }
        userRepository.save(user);

        return ApiResponse.success(approved ? "审核通过" : "已驳回");
    }

    /**
     * 转换用户DTO
     */
    private UserDTO toUserDTO(User user) {
        return UserDTO.builder()
                .id(user.getId().toString())
                .name(user.getNickname() != null ? user.getNickname() : user.getUsername())
                .avatar(user.getAvatar())
                .role(user.getRoleName())
                .status(user.getStatus() == User.STATUS_ENABLED ? "active" : "banned")
                .joinDate(user.getCreatedAt() != null
                        ? user.getCreatedAt().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .build();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class UserDTO {
        private String id;
        private String name;
        private String avatar;
        private String role;
        private String status;
        private Long joinDate;
    }
}
