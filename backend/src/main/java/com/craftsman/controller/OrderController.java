package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final UserRepository userRepository;

    @GetMapping
    public ApiResponse<OrderService.PageResult<OrderService.OrderDTO>> getOrders(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        User user = getCurrentUser(userDetails);
        String role = user.isAdmin() ? "admin" : (user.isArtisan() ? "artisan" : "consumer");
        return ApiResponse.success(orderService.getOrders(
                user.getId(),
                role,
                page,
                size,
                status,
                keyword,
                startTime,
                endTime));
    }

    @PostMapping
    public ApiResponse<List<OrderService.OrderDTO>> createOrder(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody(required = false) Map<String, Object> body) {
        try {
            User user = getCurrentUser(userDetails);
            Long userId = user.getId();
            Long addressId = body != null && body.get("addressId") != null
                    ? Long.valueOf(body.get("addressId").toString())
                    : null;
            Long productId = body != null && body.get("productId") != null
                    ? Long.valueOf(body.get("productId").toString())
                    : null;
            Integer quantity = body != null && body.get("quantity") != null
                    ? Integer.valueOf(body.get("quantity").toString())
                    : null;
            List<OrderService.OrderDTO> orders = orderService.createOrder(userId, addressId, productId, quantity, user.getRoleName());
            return ApiResponse.success("Orders created", orders);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/pay")
    public ApiResponse<String> payOrder(
            @PathVariable Long id,
            @RequestParam(defaultValue = "wechat") String paymentMethod,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            orderService.payOrder(id, user.getId(), user.getRoleName(), paymentMethod);
            return ApiResponse.success("Order paid");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}/payment-session")
    public ApiResponse<OrderService.PaymentSessionDTO> preparePaymentSession(
            @PathVariable Long id,
            @RequestParam(defaultValue = "wechat") String paymentMethod,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success("Payment session created",
                    orderService.preparePaymentSession(id, user.getId(), user.getRoleName(), paymentMethod));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/ship")
    public ApiResponse<String> shipOrder(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            String logisticsCompany = body != null ? body.get("company") : null;
            String trackingNo = body != null ? body.get("trackingNo") : null;
            orderService.shipOrder(id, user.getId(), user.getRoleName(), logisticsCompany, trackingNo);
            return ApiResponse.success("Order shipped");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/confirm")
    public ApiResponse<String> confirmOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            orderService.confirmOrder(id, user.getId(), user.getRoleName());
            return ApiResponse.success("Order confirmed");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/refund-request")
    public ApiResponse<String> requestRefund(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            orderService.requestRefund(id, user.getId(), user.getRoleName());
            return ApiResponse.success("Refund requested");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/refund")
    public ApiResponse<String> refundOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            orderService.refundOrder(id, user.getRoleName());
            return ApiResponse.success("Order refunded");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/review")
    public ApiResponse<OrderService.OrderDTO> reviewOrder(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            Integer rating = body.get("rating") instanceof Number number ? number.intValue() : null;
            String content = body.get("content") != null ? body.get("content").toString() : null;
            OrderService.OrderDTO order = orderService.reviewOrder(id, user.getId(), user.getRoleName(), rating, content);
            return ApiResponse.success("Order reviewed", order);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Long getCurrentUserId(UserDetails userDetails) {
        return getCurrentUser(userDetails).getId();
    }
}
