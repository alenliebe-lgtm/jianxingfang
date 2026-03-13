package com.craftsman.repository;

import com.craftsman.entity.CustomLogistics;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomLogisticsRepository extends JpaRepository<CustomLogistics, Long> {

    Optional<CustomLogistics> findByOrderId(Long orderId);

    Optional<CustomLogistics> findByTrackingNo(String trackingNo);
}
