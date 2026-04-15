package com.craftsman.repository;

import com.craftsman.entity.AdContent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 广告内容数据访问层
 */
@Repository
public interface AdContentRepository extends JpaRepository<AdContent, Long> {

    /**
     * 根据广告位ID查询所有广告内容
     */
    List<AdContent> findByPositionIdAndIsDeletedOrderBySortOrderAsc(Long positionId, Integer isDeleted);

    /**
     * 根据广告位ID查询启用的广告内容
     */
    List<AdContent> findByPositionIdAndStatusAndIsDeletedOrderBySortOrderAsc(
            Long positionId, Integer status, Integer isDeleted);

    /**
     * 查询当前有效的广告内容(时间范围内)
     */
    @Query("SELECT c FROM AdContent c WHERE c.positionId = :positionId " +
            "AND c.status = 1 AND c.isDeleted = 0 " +
            "AND (c.startTime IS NULL OR c.startTime <= :now) " +
            "AND (c.endTime IS NULL OR c.endTime >= :now) " +
            "ORDER BY c.sortOrder ASC")
    List<AdContent> findValidContentsByPositionId(@Param("positionId") Long positionId, @Param("now") LocalDateTime now);

    /**
     * 分页查询广告内容(管理端)
     */
    @Query("SELECT c FROM AdContent c WHERE c.isDeleted = 0 " +
            "AND (:positionId IS NULL OR c.positionId = :positionId) " +
            "AND (:status IS NULL OR c.status = :status) " +
            "AND (:keyword IS NULL OR c.title LIKE %:keyword%)")
    Page<AdContent> searchContents(@Param("positionId") Long positionId,
                                    @Param("status") Integer status,
                                    @Param("keyword") String keyword,
                                    Pageable pageable);

    /**
     * 统计广告位下的广告数量
     */
    long countByPositionIdAndIsDeleted(Long positionId, Integer isDeleted);
}
