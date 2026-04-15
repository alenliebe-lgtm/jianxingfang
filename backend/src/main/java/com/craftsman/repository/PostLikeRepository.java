package com.craftsman.repository;

import com.craftsman.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    /**
     * 查询用户对某个帖子的点赞记录
     */
    Optional<PostLike> findByUserIdAndPostId(Long userId, Long postId);

    /**
     * 查询用户点赞的所有帖子ID列表
     */
    @Query("SELECT pl.postId FROM PostLike pl WHERE pl.userId = :userId")
    List<Long> findPostIdsByUserId(@Param("userId") Long userId);

    /**
     * 查询某个帖子被点赞的次数
     */
    long countByPostId(Long postId);

    /**
     * 删除用户对某个帖子的点赞
     */
    void deleteByUserIdAndPostId(Long userId, Long postId);
}
