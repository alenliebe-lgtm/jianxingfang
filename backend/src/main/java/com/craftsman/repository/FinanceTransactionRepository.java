package com.craftsman.repository;

import com.craftsman.entity.FinanceTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 资金流水数据访问层
 */
@Repository
public interface FinanceTransactionRepository extends JpaRepository<FinanceTransaction, Long> {

    /**
     * 分页查询流水
     */
    @Query("SELECT t FROM FinanceTransaction t WHERE " +
           "(:type IS NULL OR t.type = :type) AND " +
           "(:artisanId IS NULL OR t.artisanId = :artisanId) AND " +
           "(:startTime IS NULL OR t.createdAt >= :startTime) AND " +
           "(:endTime IS NULL OR t.createdAt <= :endTime) " +
           "ORDER BY t.createdAt DESC")
    Page<FinanceTransaction> findByFilters(
            @Param("type") String type,
            @Param("artisanId") Long artisanId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            Pageable pageable);

    /**
     * 按类型统计金额总和
     */
    @Query("SELECT SUM(t.amount) FROM FinanceTransaction t WHERE t.type = :type")
    BigDecimal sumAmountByType(@Param("type") String type);

    /**
     * 统计指定时间范围内的收入
     */
    @Query("SELECT SUM(t.amount) FROM FinanceTransaction t WHERE " +
           "t.type IN ('ORDER_INCOME', 'PLATFORM_FEE') AND " +
           "t.createdAt >= :startTime AND t.createdAt <= :endTime")
    BigDecimal sumIncomeBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    /**
     * 统计指定时间范围内的支出
     */
    @Query("SELECT SUM(t.amount) FROM FinanceTransaction t WHERE " +
           "t.type IN ('SETTLEMENT_OUT', 'REFUND') AND " +
           "t.createdAt >= :startTime AND t.createdAt <= :endTime")
    BigDecimal sumExpenseBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
}
