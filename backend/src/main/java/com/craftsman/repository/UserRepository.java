package com.craftsman.repository;

import com.craftsman.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 用户数据访问层
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 根据用户名查找用户
     */
    Optional<User> findByUsername(String username);

    /**
     * 根据手机号查找用户
     */
    Optional<User> findByMobile(String mobile);

    /**
     * 检查用户名是否存在
     */
    boolean existsByUsername(String username);

    /**
     * 检查手机号是否存在
     */
    boolean existsByMobile(String mobile);

    /**
     * 根据角色查找用户列表
     */
    List<User> findByRoleAndIsDeleted(Integer role, Integer isDeleted);

    /**
     * 分页查询用户(排除已删除)
     */
    Page<User> findByIsDeleted(Integer isDeleted, Pageable pageable);

    /**
     * 查询热门匠人(按关注数排序，简化版本)
     */
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.status = 1 AND u.isDeleted = 0 ORDER BY u.createdAt DESC")
    List<User> findPopularArtisans(@Param("role") Integer role, Pageable pageable);

    /**
     * 统计用户总数
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.isDeleted = 0")
    long countActiveUsers();

    /**
     * 统计匠人数量
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.role = 2 AND u.status = 1 AND u.isDeleted = 0")
    long countActiveArtisans();

    /**
     * 查询待审核匠人
     */
    List<User> findByRoleAndVerifyStatusAndIsDeleted(Integer role, Integer verifyStatus, Integer isDeleted);
}
