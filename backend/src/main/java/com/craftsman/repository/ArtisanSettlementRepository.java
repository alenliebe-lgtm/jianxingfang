package com.craftsman.repository;

import com.craftsman.entity.ArtisanSettlement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 匠人结算数据访问层
 */
@Repository
public interface ArtisanSettlementRepository extends JpaRepository<ArtisanSettlement, Long> {

    /**
     * 分页查询结算记录
     */
    @Query("SELECT s FROM ArtisanSettlement s WHERE " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:artisanId IS NULL OR s.artisanId = :artisanId) " +
           "ORDER BY s.appliedAt DESC")
    Page<ArtisanSettlement> findByFilters(
            @Param("status") String status,
            @Param("artisanId") Long artisanId,
            Pageable pageable);

    /**
     * 查询匠人待结算金额
     */
    @Query("SELECT SUM(s.amount) FROM ArtisanSettlement s WHERE " +
           "s.artisanId = :artisanId AND s.status = 'PENDING'")
    BigDecimal sumPendingAmountByArtisan(@Param("artisanId") Long artisanId);

    /**
     * 统计待结算总额
     */
    @Query("SELECT SUM(s.amount) FROM ArtisanSettlement s WHERE s.status = 'PENDING'")
    BigDecimal sumPendingAmount();

    /**
     * 统计已结算总额
     */
    @Query("SELECT SUM(s.amount) FROM ArtisanSettlement s WHERE s.status = 'COMPLETED'")
    BigDecimal sumCompletedAmount();

    /**
     * 按匠人分组统计待结算金额
     */
    @Query("SELECT s.artisanId, s.artisanName, SUM(s.amount) as totalAmount, COUNT(s.id) as orderCount " +
           "FROM ArtisanSettlement s WHERE s.status = 'PENDING' " +
           "GROUP BY s.artisanId, s.artisanName")
    List<Object[]> sumPendingByArtisan();
}
