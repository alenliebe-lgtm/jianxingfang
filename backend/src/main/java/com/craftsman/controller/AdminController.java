package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.AdminService;
import com.craftsman.service.CommunityPostService;
import com.craftsman.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final UserRepository userRepository;
    private final ProductService productService;
    private final CommunityPostService communityPostService;

    @GetMapping("/stats")
    public ApiResponse<AdminService.AdminStatsDTO> getStats() {
        return ApiResponse.success(adminService.getStats());
    }

    @GetMapping("/users")
    public ApiResponse<List<UserDTO>> getUsers() {
        List<User> users = userRepository.findByIsDeleted(0, PageRequest.of(0, 100)).getContent();
        List<UserDTO> dtos = users.stream().map(this::toUserDTO).toList();
        return ApiResponse.success(dtos);
    }

    @PutMapping("/users/{id}/status")
    public ApiResponse<String> updateUserStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        String status = body.get("status");
        user.setStatus("active".equals(status) ? User.STATUS_ENABLED : User.STATUS_DISABLED);
        userRepository.save(user);

        return ApiResponse.success("用户状态已更新");
    }

    @GetMapping("/products")
    public ApiResponse<Page<ProductDTO>> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(productService.getAllProductsAdmin(page, size));
    }

    @PutMapping("/products/{id}/status")
    public ApiResponse<String> updateProductStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        productService.updateProductStatus(id, body.get("status"));
        return ApiResponse.success("商品状态已更新");
    }

    @GetMapping("/pending-artisans")
    public ApiResponse<List<Map<String, Object>>> getPendingArtisans() {
        List<User> pending = userRepository.findByRoleAndVerifyStatusAndIsDeleted(
                User.ROLE_ARTISAN, User.VERIFY_PENDING, 0);
        List<Map<String, Object>> result = pending.stream().map(user -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", user.getId());
            item.put("name", user.getNickname() != null ? user.getNickname() : user.getUsername());
            item.put("skills", user.getSkills() != null ? user.getSkills() : "未填写");
            item.put("portfolio", user.getPortfolio() != null ? user.getPortfolio() : "");
            item.put("bio", user.getBio() != null ? user.getBio() : "");
            item.put("applyTime", user.getCreatedAt() != null
                    ? user.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : System.currentTimeMillis());
            return item;
        }).toList();
        return ApiResponse.success(result);
    }

    @PutMapping("/artisans/{id}/verify")
    public ApiResponse<String> verifyArtisan(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (approved) {
            user.setVerifyStatus(User.VERIFY_APPROVED);
            user.setStatus(User.STATUS_ENABLED);
        } else {
            user.setVerifyStatus(User.VERIFY_REJECTED);
            user.setStatus(User.STATUS_DISABLED);
        }
        userRepository.save(user);

        return ApiResponse.success(approved ? "审核通过" : "已驳回");
    }

    @GetMapping("/posts")
    public ApiResponse<List<CommunityPostService.CommunityPostDTO>> getPosts(
            @RequestParam(required = false) String status) {
        return ApiResponse.success(communityPostService.getPostsForAdmin(status));
    }

    @PutMapping("/posts/{id}/review")
    public ApiResponse<CommunityPostService.CommunityPostDTO> reviewPost(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User reviewer = getCurrentUser(userDetails);
            boolean approved = Boolean.TRUE.equals(body.get("approved"));
            String comment = body.get("comment") == null ? null : body.get("comment").toString();
            return ApiResponse.success(communityPostService.reviewPost(id, reviewer.getId(), approved, comment));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    private UserDTO toUserDTO(User user) {
        return UserDTO.builder()
                .id(user.getId().toString())
                .name(user.getNickname() != null ? user.getNickname() : user.getUsername())
                .avatar(user.getAvatar())
                .role(user.getRoleName())
                .status(user.getStatus() == User.STATUS_ENABLED ? "active" : "banned")
                .joinDate(user.getCreatedAt() != null
                        ? user.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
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
