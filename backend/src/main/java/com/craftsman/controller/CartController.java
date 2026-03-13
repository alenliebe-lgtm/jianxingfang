package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final UserRepository userRepository;

    @GetMapping
    public ApiResponse<List<CartService.CartItemDTO>> getCart(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = getCurrentUserId(userDetails);
        return ApiResponse.success(cartService.getCart(userId));
    }

    @PostMapping
    public ApiResponse<String> addToCart(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> body) {
        Long userId = getCurrentUserId(userDetails);
        Long productId = parseProductId(body.get("productId"));

        if (productId == null || productId <= 0) {
            return ApiResponse.error("商品ID无效");
        }

        cartService.addToCart(userId, productId);
        return ApiResponse.success("Added to cart");
    }

    @PutMapping("/{id}")
    public ApiResponse<String> updateQuantity(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        Integer delta = body.get("delta");
        if (delta == null) {
            return ApiResponse.error("delta is required");
        }

        Long userId = getCurrentUserId(userDetails);
        cartService.updateQuantity(userId, id, delta);
        return ApiResponse.success("Cart updated");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<String> removeFromCart(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = getCurrentUserId(userDetails);
        cartService.removeFromCart(userId, id);
        return ApiResponse.success("Removed from cart");
    }

    private Long getCurrentUserId(UserDetails userDetails) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return user.getId();
    }

    private Long parseProductId(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
