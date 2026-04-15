package com.craftsman.repository;

import com.craftsman.entity.UserProductView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserProductViewRepository extends JpaRepository<UserProductView, Long> {

    Optional<UserProductView> findByUserIdAndProductId(Long userId, Long productId);

    List<UserProductView> findByUserIdOrderByLastViewedAtDesc(Long userId);
}
