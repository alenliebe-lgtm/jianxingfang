package com.craftsman.repository;

import com.craftsman.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 帖子点赞数据访问层
 */
@Repository
public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    /**
     * 某帖子的点赞总数
     */
    Long countByPostId(Long postId);

    /**
     * 某用户对某帖子的点赞记录（用于判断是否已点赞）
     */
    PostLike findByPostIdAndUserId(Long postId, Long userId);

    /**
     * 某用户点赞过的所有帖子 ID
     */
    @Query("SELECT p.postId FROM PostLike p WHERE p.userId = :userId")
    List<Long> findPostIdByUserId(@Param("userId") Long userId);

    /**
     * 删除某用户对某帖子的点赞（取消点赞）
     */
    @Modifying
    @Query("DELETE FROM PostLike p WHERE p.postId = :postId AND p.userId = :userId")
    void deleteByPostIdAndUserId(@Param("postId") Long postId, @Param("userId") Long userId);
}