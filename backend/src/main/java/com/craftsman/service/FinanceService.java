package com.craftsman.service;

import com.craftsman.entity.ArtisanSettlement;
import com.craftsman.entity.FinanceTransaction;
import com.craftsman.entity.User;
import com.craftsman.repository.ArtisanSettlementRepository;
import com.craftsman.repository.FinanceTransactionRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 财务管理服务
 */
@Service
@RequiredArgsConstructor
public class FinanceService {

    private final FinanceTransactionRepository transactionRepository;
    private final ArtisanSettlementRepository settlementRepository;
    private final UserRepository userRepository;

    // ============ 资金流水 ============

    /**
     * 分页获取资金流水
     */
    public Page<TransactionDTO> getTransactions(String type, Long artisanId, 
            LocalDateTime startTime, LocalDateTime endTime, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<FinanceTransaction> transactions = transactionRepository.findByFilters(
                type, artisanId, startTime, endTime, pageable);
        return transactions.map(this::toTransactionDTO);
    }

    // ============ 匠人结算 ============

    /**
     * 分页获取结算记录
     */
    public Page<SettlementDTO> getSettlements(String status, Long artisanId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ArtisanSettlement> settlements = settlementRepository.findByFilters(status, artisanId, pageable);
        return settlements.map(this::toSettlementDTO);
    }

    /**
     * 获取待结算匠人列表
     */
    public List<ArtisanPendingSettlementDTO> getPendingArtisans() {
        List<Object[]> results = settlementRepository.sumPendingByArtisan();
        List<ArtisanPendingSettlementDTO> dtos = new ArrayList<>();
        for (Object[] row : results) {
            Long artisanId = (Long) row[0];
            String artisanName = (String) row[1];
            BigDecimal totalAmount = (BigDecimal) row[2];
            Long orderCount = (Long) row[3];
            
            dtos.add(ArtisanPendingSettlementDTO.builder()
                    .artisanId(artisanId)
                    .artisanName(artisanName)
                    .pendingAmount(totalAmount != null ? totalAmount : BigDecimal.ZERO)
                    .orderCount(orderCount != null ? orderCount.intValue() : 0)
                    .build());
        }
        return dtos;
    }

    /**
     * 创建结算申请
     */
    @Transactional
    public SettlementDTO createSettlement(SettlementRequest request) {
        User artisan = userRepository.findById(request.getArtisanId())
                .orElseThrow(() -> new RuntimeException("匠人不存在"));

        if (artisan.getRole() != User.ROLE_ARTISAN) {
            throw new RuntimeException("用户不是匠人");
        }

        String artisanName = artisan.getNickname() != null ? artisan.getNickname() : artisan.getUsername();

        ArtisanSettlement settlement = ArtisanSettlement.builder()
                .artisanId(request.getArtisanId())
                .artisanName(artisanName)
                .amount(request.getAmount())
                .orderCount(request.getOrderCount() != null ? request.getOrderCount() : 1)
                .status(ArtisanSettlement.STATUS_PENDING)
                .remark(request.getRemark())
                .build();

        ArtisanSettlement saved = settlementRepository.save(settlement);
        return toSettlementDTO(saved);
    }

    /**
     * 确认结算(标记为已完成)
     */
    @Transactional
    public SettlementDTO confirmSettlement(Long id) {
        ArtisanSettlement settlement = settlementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("结算记录不存在"));

        if (!ArtisanSettlement.STATUS_PENDING.equals(settlement.getStatus())) {
            throw new RuntimeException("只能确认待处理的结算记录");
        }

        settlement.setStatus(ArtisanSettlement.STATUS_COMPLETED);
        settlement.setCompletedAt(LocalDateTime.now());
        ArtisanSettlement saved = settlementRepository.save(settlement);

        // 记录流水
        FinanceTransaction transaction = FinanceTransaction.builder()
                .type(FinanceTransaction.TYPE_SETTLEMENT_OUT)
                .amount(settlement.getAmount().negate())
                .artisanId(settlement.getArtisanId())
                .artisanName(settlement.getArtisanName())
                .remark("结算单号: " + settlement.getSettlementNo())
                .build();
        transactionRepository.save(transaction);

        return toSettlementDTO(saved);
    }

    // ============ 统计概览 ============

    /**
     * 获取财务概览
     */
    public FinanceOverviewDTO getOverview() {
        // 计算各项统计
        BigDecimal totalIncome = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_ORDER_INCOME);
        BigDecimal totalFee = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_PLATFORM_FEE);
        BigDecimal totalSettlement = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_SETTLEMENT_OUT);
        BigDecimal totalRefund = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_REFUND);

        BigDecimal pendingSettlement = settlementRepository.sumPendingAmount();
        BigDecimal completedSettlement = settlementRepository.sumCompletedAmount();

        return FinanceOverviewDTO.builder()
                .totalIncome(totalIncome != null ? totalIncome : BigDecimal.ZERO)
                .totalFee(totalFee != null ? totalFee : BigDecimal.ZERO)
                .totalSettlement(totalSettlement != null ? totalSettlement.abs() : BigDecimal.ZERO)
                .totalRefund(totalRefund != null ? totalRefund.abs() : BigDecimal.ZERO)
                .pendingSettlement(pendingSettlement != null ? pendingSettlement : BigDecimal.ZERO)
                .completedSettlement(completedSettlement != null ? completedSettlement : BigDecimal.ZERO)
                .platformBalance(calculatePlatformBalance())
                .build();
    }

    private BigDecimal calculatePlatformBalance() {
        BigDecimal income = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_ORDER_INCOME);
        BigDecimal fee = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_PLATFORM_FEE);
        BigDecimal settlement = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_SETTLEMENT_OUT);
        BigDecimal refund = transactionRepository.sumAmountByType(FinanceTransaction.TYPE_REFUND);

        BigDecimal result = BigDecimal.ZERO;
        if (income != null) result = result.add(income);
        if (fee != null) result = result.add(fee);
        if (settlement != null) result = result.add(settlement);
        if (refund != null) result = result.add(refund);

        return result;
    }

    // ============ DTO转换 ============

    private TransactionDTO toTransactionDTO(FinanceTransaction t) {
        return TransactionDTO.builder()
                .id(t.getId())
                .orderId(t.getOrderId())
                .orderNo(t.getOrderNo())
                .type(t.getType())
                .typeLabel(getTypeLabel(t.getType()))
                .amount(t.getAmount())
                .artisanId(t.getArtisanId())
                .artisanName(t.getArtisanName())
                .remark(t.getRemark())
                .createdAt(t.getCreatedAt() != null 
                        ? t.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : null)
                .build();
    }

    private SettlementDTO toSettlementDTO(ArtisanSettlement s) {
        return SettlementDTO.builder()
                .id(s.getId())
                .settlementNo(s.getSettlementNo())
                .artisanId(s.getArtisanId())
                .artisanName(s.getArtisanName())
                .amount(s.getAmount())
                .orderCount(s.getOrderCount())
                .status(s.getStatus())
                .statusLabel(getSettlementStatusLabel(s.getStatus()))
                .appliedAt(s.getAppliedAt() != null 
                        ? s.getAppliedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : null)
                .completedAt(s.getCompletedAt() != null 
                        ? s.getCompletedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : null)
                .remark(s.getRemark())
                .build();
    }

    private String getTypeLabel(String type) {
        return switch (type) {
            case "ORDER_INCOME" -> "订单收入";
            case "SETTLEMENT_OUT" -> "匠人结算";
            case "PLATFORM_FEE" -> "平台服务费";
            case "REFUND" -> "退款";
            default -> type;
        };
    }

    private String getSettlementStatusLabel(String status) {
        return switch (status) {
            case "PENDING" -> "待处理";
            case "PROCESSING" -> "处理中";
            case "COMPLETED" -> "已完成";
            default -> status;
        };
    }

    // ============ DTO定义 ============

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TransactionDTO {
        private Long id;
        private Long orderId;
        private String orderNo;
        private String type;
        private String typeLabel;
        private BigDecimal amount;
        private Long artisanId;
        private String artisanName;
        private String remark;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class SettlementDTO {
        private Long id;
        private String settlementNo;
        private Long artisanId;
        private String artisanName;
        private BigDecimal amount;
        private Integer orderCount;
        private String status;
        private String statusLabel;
        private Long appliedAt;
        private Long completedAt;
        private String remark;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ArtisanPendingSettlementDTO {
        private Long artisanId;
        private String artisanName;
        private BigDecimal pendingAmount;
        private Integer orderCount;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class FinanceOverviewDTO {
        private BigDecimal totalIncome;       // 总收入
        private BigDecimal totalFee;          // 平台服务费
        private BigDecimal totalSettlement;   // 已结算金额
        private BigDecimal totalRefund;       // 退款总额
        private BigDecimal pendingSettlement; // 待结算金额
        private BigDecimal completedSettlement; // 已完成结算
        private BigDecimal platformBalance;   // 平台余额
    }

    @lombok.Data
    public static class SettlementRequest {
        private Long artisanId;
        private BigDecimal amount;
        private Integer orderCount;
        private String remark;
    }
}
