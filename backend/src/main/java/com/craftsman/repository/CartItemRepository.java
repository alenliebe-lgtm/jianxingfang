package com.craftsman.repository;

import com.craftsman.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 购物车数据访问层
 */
@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    /**
     * 查询用户购物车
     */
    List<CartItem> findByUserId(Long userId);

    /**
     * 查询用户购物车中的某商品
     */
    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    /**
     * 删除用户购物车
     */
    void deleteByUserId(Long userId);
}
