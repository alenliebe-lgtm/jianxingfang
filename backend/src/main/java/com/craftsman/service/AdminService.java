package com.craftsman.service;

import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 管理后台服务
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    /**
     * 获取平台统计数据
     */
    public AdminStatsDTO getStats() {
        // 计算GMV(简化为订单数*平均单价)
        long orderCount = orderRepository.count();
        BigDecimal totalGMV = BigDecimal.valueOf(orderCount * 500); // 假设平均单价500

        // 1. 计算待结算给匠人的部分 (已付款、已发货的订单金额 * 0.95)
        BigDecimal activeAmount = orderRepository.sumTotalAmountByStatuses(List.of(
                com.craftsman.entity.Order.STATUS_PAID,
                com.craftsman.entity.Order.STATUS_SHIPPED));
        BigDecimal pendingSettlement = activeAmount.multiply(new BigDecimal("0.95"));

        // 2. 计算平台已入账手续费 (已完成订单金额 * 0.05)
        BigDecimal completedAmount = orderRepository.sumTotalAmountByStatuses(List.of(
                com.craftsman.entity.Order.STATUS_COMPLETED));
        BigDecimal feeIncome = completedAmount.multiply(new BigDecimal("0.05"));

        return AdminStatsDTO.builder()
                .totalGMV(totalGMV)
                .totalUsers(userRepository.countActiveUsers())
                .activeArtisans(userRepository.countActiveArtisans())
                .totalOrders(orderCount)
                .hotCategories(List.of(
                        Map.of("name", "陶瓷", "value", 35),
                        Map.of("name", "皮具", "value", 25),
                        Map.of("name", "木作", "value", 20),
                        Map.of("name", "首饰", "value", 15),
                        Map.of("name", "其他", "value", 5)))
                .pendingSettlement(pendingSettlement)
                .feeIncome(feeIncome)
                .build();
    }

    /**
     * 管理统计DTO
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AdminStatsDTO {
        private BigDecimal totalGMV;
        private long totalUsers;
        private long activeArtisans;
        private long totalOrders;
        private List<Map<String, Object>> hotCategories;
        private BigDecimal pendingSettlement;
        private BigDecimal feeIncome;
    }
}
