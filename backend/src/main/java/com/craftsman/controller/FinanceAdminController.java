package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.service.FinanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 财务管理控制器(后台管理)
 */
@RestController
@RequestMapping("/api/admin/finance")
@RequiredArgsConstructor
public class FinanceAdminController {

    private final FinanceService financeService;

    // ============ 资金流水 ============

    /**
     * 分页获取资金流水
     */
    @GetMapping("/transactions")
    public ApiResponse<Page<FinanceService.TransactionDTO>> getTransactions(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long artisanId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(financeService.getTransactions(type, artisanId, startTime, endTime, page, size));
    }

    // ============ 匠人结算 ============

    /**
     * 分页获取结算记录
     */
    @GetMapping("/settlements")
    public ApiResponse<Page<FinanceService.SettlementDTO>> getSettlements(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long artisanId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(financeService.getSettlements(status, artisanId, page, size));
    }

    /**
     * 获取待结算匠人列表
     */
    @GetMapping("/settlements/pending-artisans")
    public ApiResponse<List<FinanceService.ArtisanPendingSettlementDTO>> getPendingArtisans() {
        return ApiResponse.success(financeService.getPendingArtisans());
    }

    /**
     * 创建结算申请
     */
    @PostMapping("/settlements")
    public ApiResponse<FinanceService.SettlementDTO> createSettlement(
            @RequestBody FinanceService.SettlementRequest request) {
        try {
            FinanceService.SettlementDTO settlement = financeService.createSettlement(request);
            return ApiResponse.success("结算申请已创建", settlement);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 确认结算
     */
    @PutMapping("/settlements/{id}/confirm")
    public ApiResponse<FinanceService.SettlementDTO> confirmSettlement(@PathVariable Long id) {
        try {
            FinanceService.SettlementDTO settlement = financeService.confirmSettlement(id);
            return ApiResponse.success("结算已确认完成", settlement);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // ============ 统计概览 ============

    /**
     * 获取财务概览
     */
    @GetMapping("/overview")
    public ApiResponse<FinanceService.FinanceOverviewDTO> getOverview() {
        return ApiResponse.success(financeService.getOverview());
    }
}
