package com.craftsman.repository;

import com.craftsman.entity.CustomProductionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomProductionLogRepository extends JpaRepository<CustomProductionLog, Long> {

    List<CustomProductionLog> findByOrderIdOrderByCreatedAtAsc(Long orderId);

    List<CustomProductionLog> findByArtisanIdOrderByCreatedAtDesc(Long artisanId);
}
