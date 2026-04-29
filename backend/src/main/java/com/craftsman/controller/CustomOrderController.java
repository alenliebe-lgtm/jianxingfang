package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.CustomOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/custom/orders")
@RequiredArgsConstructor
public class CustomOrderController {

    private final CustomOrderService customOrderService;
    private final UserRepository userRepository;

    @PostMapping
    public ApiResponse<CustomOrderService.CustomOrderDTO> createOrder(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> body) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.createOrder(user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping
    public ApiResponse<List<CustomOrderService.CustomOrderDTO>> getOrders(
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.getOrders(user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}")
    public ApiResponse<CustomOrderService.CustomOrderDTO> getOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.getOrder(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/confirmation")
    public ApiResponse<CustomOrderService.CustomOrderDTO> updateConfirmation(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.updateConfirmation(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/sign")
    public ApiResponse<CustomOrderService.CustomOrderDTO> signConfirmation(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.signConfirmation(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/stage")
    public ApiResponse<CustomOrderService.CustomOrderDTO> updateStage(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.updateStage(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/qc-required")
    public ApiResponse<CustomOrderService.CustomOrderDTO> setQcRequired(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            boolean required = Boolean.TRUE.equals(body.get("required"));
            return ApiResponse.success(customOrderService.setQcRequired(id, user.getId(), user.getRoleName(), required));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/qc-pass")
    public ApiResponse<CustomOrderService.CustomOrderDTO> setQcPassed(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            boolean passed = Boolean.TRUE.equals(body.get("passed"));
            return ApiResponse.success(customOrderService.setQcPassed(id, user.getId(), user.getRoleName(), passed));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/delivered")
    public ApiResponse<CustomOrderService.CustomOrderDTO> markDelivered(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            Integer afterSaleDays = body == null ? null : toInteger(body.get("afterSaleDays"));
            return ApiResponse.success(customOrderService.markDelivered(id, user.getId(), user.getRoleName(), afterSaleDays));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/refund-request")
    public ApiResponse<CustomOrderService.CustomOrderDTO> requestRefund(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.requestRefund(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/refund")
    public ApiResponse<CustomOrderService.CustomOrderDTO> refund(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.refundOrder(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/complete")
    public ApiResponse<CustomOrderService.CustomOrderDTO> complete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.completeOrder(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/after-sale")
    public ApiResponse<CustomOrderService.CustomOrderDTO> openAfterSale(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.openAfterSale(
                    id, user.getId(), user.getRoleName(), body != null ? (String) body.get("reason") : null));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/communications")
    public ApiResponse<CustomOrderService.CommunicationLogDTO> addCommunication(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.addCommunicationLog(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}/communications")
    public ApiResponse<List<CustomOrderService.CommunicationLogDTO>> getCommunications(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.getCommunicationLogs(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/productions")
    public ApiResponse<CustomOrderService.ProductionLogDTO> addProduction(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.addProductionLog(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}/productions")
    public ApiResponse<List<CustomOrderService.ProductionLogDTO>> getProductions(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.getProductionLogs(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/logistics")
    public ApiResponse<CustomOrderService.LogisticsDTO> updateLogistics(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.updateLogistics(id, user.getId(), user.getRoleName(), body));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}/logistics")
    public ApiResponse<CustomOrderService.LogisticsDTO> getLogistics(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            return ApiResponse.success(customOrderService.getLogistics(id, user.getId(), user.getRoleName()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        return Integer.parseInt(value.toString());
    }
}
