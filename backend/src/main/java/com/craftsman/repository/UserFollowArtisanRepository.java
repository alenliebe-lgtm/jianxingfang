package com.craftsman.repository;

import com.craftsman.entity.UserFollowArtisan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserFollowArtisanRepository extends JpaRepository<UserFollowArtisan, Long> {

    boolean existsByUserIdAndArtisanId(Long userId, Long artisanId);

    Optional<UserFollowArtisan> findByUserIdAndArtisanId(Long userId, Long artisanId);

    List<UserFollowArtisan> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByArtisanId(Long artisanId);

    @Transactional
    void deleteByUserIdAndArtisanId(Long userId, Long artisanId);
}
