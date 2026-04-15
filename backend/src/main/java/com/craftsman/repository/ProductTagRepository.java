package com.craftsman.repository;

import com.craftsman.entity.ProductTag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 商品标签数据访问层
 */
@Repository
public interface ProductTagRepository extends JpaRepository<ProductTag, Long> {

    /**
     * 根据名称查找标签
     */
    Optional<ProductTag> findByName(String name);

    /**
     * 查找启用的标签
     */
    List<ProductTag> findByStatusOrderBySortOrderAsc(Integer status);

    /**
     * 分页查询标签
     */
    @Query("SELECT t FROM ProductTag t WHERE " +
           "(:keyword IS NULL OR t.name LIKE %:keyword%) AND " +
           "(:status IS NULL OR t.status = :status) " +
           "ORDER BY t.sortOrder ASC")
    Page<ProductTag> findByKeywordAndStatus(
            @Param("keyword") String keyword,
            @Param("status") Integer status,
            Pageable pageable);

    /**
     * 统计启用的标签数量
     */
    long countByStatus(Integer status);
}
