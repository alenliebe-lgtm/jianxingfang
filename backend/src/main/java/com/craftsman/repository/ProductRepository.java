package com.craftsman.repository;

import com.craftsman.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品数据访问层
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * 查询上架商品(分页)
     */
    Page<Product> findByStatusAndIsDeleted(Integer status, Integer isDeleted, Pageable pageable);

    /**
     * 根据分类查询商品
     */
    Page<Product> findByCategoryIdAndStatusAndIsDeleted(Long categoryId, Integer status, Integer isDeleted,
            Pageable pageable);

    /**
     * 根据匠人查询商品
     */
    List<Product> findByArtisanIdAndIsDeleted(Long artisanId, Integer isDeleted);

    /**
     * 搜索商品(名称模糊匹配)
     */
    @Query("SELECT p FROM Product p WHERE p.status = 1 AND p.isDeleted = 0 " +
            "AND (p.name LIKE %:keyword% OR p.subTitle LIKE %:keyword%)")
    Page<Product> searchProducts(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 按价格范围筛选
     */
    @Query("SELECT p FROM Product p WHERE p.status = 1 AND p.isDeleted = 0 " +
            "AND p.priceMin >= :minPrice AND p.priceMin <= :maxPrice")
    Page<Product> findByPriceRange(@Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);

    /**
     * 综合筛选查询
     */
    @Query("SELECT p FROM Product p WHERE p.status = 1 AND p.isDeleted = 0 " +
            "AND (:categoryId IS NULL OR p.categoryId = :categoryId) " +
            "AND (:keyword IS NULL OR p.name LIKE %:keyword% OR p.subTitle LIKE %:keyword%) " +
            "AND (:minPrice IS NULL OR p.priceMin >= :minPrice) " +
            "AND (:maxPrice IS NULL OR p.priceMin <= :maxPrice)")
    Page<Product> findWithFilters(@Param("categoryId") Long categoryId,
            @Param("keyword") String keyword,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);

    /**
     * 查询所有商品(管理员)
     */
    Page<Product> findByIsDeleted(Integer isDeleted, Pageable pageable);
}
