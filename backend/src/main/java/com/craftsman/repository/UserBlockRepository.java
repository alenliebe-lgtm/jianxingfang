package com.craftsman.repository;

import com.craftsman.entity.UserBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户拉黑数据访问层
 */
@Repository
public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {

    /**
     * 某用户拉黑的所有用户 ID
     */
    @Query("SELECT u.blockedId FROM UserBlock u WHERE u.blockerId = :blockerId")
    List<Long> findBlockedIdByBlockerId(@Param("blockerId") Long blockerId);

    /**
     * 判断某用户是否拉黑了另一用户
     */
    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    /**
     * 取消拉黑
     */
    @Modifying
    @Query("DELETE FROM UserBlock u WHERE u.blockerId = :blockerId AND u.blockedId = :blockedId")
    void deleteByBlockerIdAndBlockedId(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);
}