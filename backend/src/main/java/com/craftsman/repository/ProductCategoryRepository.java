package com.craftsman.repository;

import com.craftsman.entity.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 商品分类数据访问层
 */
@Repository
public interface ProductCategoryRepository extends JpaRepository<ProductCategory, Long> {

    /**
     * 查询一级分类
     */
    List<ProductCategory> findByParentIdAndIsDeletedOrderBySortOrderAsc(Long parentId, Integer isDeleted);

    /**
     * 查询所有有效分类
     */
    List<ProductCategory> findByIsDeletedOrderBySortOrderAsc(Integer isDeleted);
}
