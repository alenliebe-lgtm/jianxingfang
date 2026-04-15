package com.craftsman.repository;

import com.craftsman.entity.AdPosition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 广告位数据访问层
 */
@Repository
public interface AdPositionRepository extends JpaRepository<AdPosition, Long> {

    /**
     * 查询所有启用的广告位
     */
    List<AdPosition> findByStatusAndIsDeletedOrderBySortOrderDesc(Integer status, Integer isDeleted);

    /**
     * 根据位置编码查询
     */
    Optional<AdPosition> findByPositionCodeAndIsDeleted(String positionCode, Integer isDeleted);

    /**
     * 分页查询广告位(管理端)
     */
    Page<AdPosition> findByIsDeleted(Integer isDeleted, Pageable pageable);

    /**
     * 搜索广告位(名称/编码模糊匹配)
     */
    @Query("SELECT p FROM AdPosition p WHERE p.isDeleted = 0 " +
            "AND (:keyword IS NULL OR p.positionName LIKE %:keyword% OR p.positionCode LIKE %:keyword%)")
    Page<AdPosition> searchPositions(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 检查位置编码是否存在(排除指定ID)
     */
    @Query("SELECT COUNT(p) > 0 FROM AdPosition p WHERE p.positionCode = :positionCode " +
            "AND p.isDeleted = 0 AND (:id IS NULL OR p.id <> :id)")
    boolean existsByPositionCodeExcludingId(@Param("positionCode") String positionCode, @Param("id") Long id);
}
