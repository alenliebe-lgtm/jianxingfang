package com.craftsman.repository;

import com.craftsman.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNo(String orderNo);

    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Order> findAllByOrderByCreatedAtDesc();

    boolean existsByIdAndUserId(Long id, Long userId);

    long countByStatus(String status);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status IN :statuses")
    BigDecimal sumTotalAmountByStatuses(@Param("statuses") List<String> statuses);

    @Query(
            "SELECT DISTINCT o FROM Order o JOIN OrderItem oi ON oi.orderId = o.id " +
                    "JOIN Product p ON p.id = oi.productId " +
                    "WHERE p.artisanId = :artisanId ORDER BY o.createdAt DESC")
    List<Order> findByArtisanIdOrderByCreatedAtDesc(@Param("artisanId") Long artisanId);

    @Query(
            "SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END " +
                    "FROM Order o JOIN OrderItem oi ON oi.orderId = o.id " +
                    "JOIN Product p ON p.id = oi.productId " +
                    "WHERE o.id = :orderId AND p.artisanId = :artisanId")
    boolean existsByOrderIdAndArtisanId(
            @Param("orderId") Long orderId,
            @Param("artisanId") Long artisanId);

    @Query(value = """
            SELECT o FROM Order o
            WHERE o.userId = :userId
              AND (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword%
                   OR EXISTS (
                      SELECT oi.id FROM OrderItem oi
                      WHERE oi.orderId = o.id AND oi.productName LIKE %:keyword%
                   ))
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """, countQuery = """
            SELECT COUNT(o) FROM Order o
            WHERE o.userId = :userId
              AND (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword%
                   OR EXISTS (
                      SELECT oi.id FROM OrderItem oi
                      WHERE oi.orderId = o.id AND oi.productName LIKE %:keyword%
                   ))
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """)
    Page<Order> findConsumerOrders(
            @Param("userId") Long userId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            Pageable pageable);

    @Query(value = """
            SELECT o FROM Order o
            WHERE (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword%
                   OR EXISTS (
                      SELECT oi.id FROM OrderItem oi
                      WHERE oi.orderId = o.id AND oi.productName LIKE %:keyword%
                   ))
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """, countQuery = """
            SELECT COUNT(o) FROM Order o
            WHERE (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword%
                   OR EXISTS (
                      SELECT oi.id FROM OrderItem oi
                      WHERE oi.orderId = o.id AND oi.productName LIKE %:keyword%
                   ))
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """)
    Page<Order> findAdminOrders(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            Pageable pageable);

    @Query(value = """
            SELECT DISTINCT o FROM Order o
            JOIN OrderItem oi ON oi.orderId = o.id
            JOIN Product p ON p.id = oi.productId
            WHERE p.artisanId = :artisanId
              AND (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword% OR oi.productName LIKE %:keyword%)
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """, countQuery = """
            SELECT COUNT(DISTINCT o.id) FROM Order o
            JOIN OrderItem oi ON oi.orderId = o.id
            JOIN Product p ON p.id = oi.productId
            WHERE p.artisanId = :artisanId
              AND (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL OR o.orderNo LIKE %:keyword% OR oi.productName LIKE %:keyword%)
              AND (:startTime IS NULL OR o.createdAt >= :startTime)
              AND (:endTime IS NULL OR o.createdAt <= :endTime)
            """)
    Page<Order> findArtisanOrders(
            @Param("artisanId") Long artisanId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            Pageable pageable);

    @Query("""
            SELECT oi.productId AS productId,
                   AVG(o.reviewRating) AS averageRating,
                   COUNT(o.id) AS reviewCount
            FROM Order o
            JOIN OrderItem oi ON oi.orderId = o.id
            WHERE oi.productId IN :productIds
              AND o.reviewRating IS NOT NULL
              AND o.reviewedAt IS NOT NULL
            GROUP BY oi.productId
            """)
    List<ProductReviewAggregate> summarizeProductReviews(@Param("productIds") List<Long> productIds);

    @Query("""
            SELECT DISTINCT o FROM Order o
            JOIN OrderItem oi ON oi.orderId = o.id
            WHERE oi.productId = :productId
              AND o.reviewRating IS NOT NULL
              AND o.reviewedAt IS NOT NULL
            ORDER BY o.reviewedAt DESC
            """)
    List<Order> findReviewedOrdersByProductId(@Param("productId") Long productId);

    interface ProductReviewAggregate {
        Long getProductId();

        Double getAverageRating();

        Long getReviewCount();
    }
}
