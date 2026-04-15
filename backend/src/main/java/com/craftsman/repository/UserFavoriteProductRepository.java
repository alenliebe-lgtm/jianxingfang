package com.craftsman.repository;

import com.craftsman.entity.UserFavoriteProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserFavoriteProductRepository extends JpaRepository<UserFavoriteProduct, Long> {

    List<UserFavoriteProduct> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<UserFavoriteProduct> findByUserIdAndProductId(Long userId, Long productId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    void deleteByUserIdAndProductId(Long userId, Long productId);
}
