package com.craftsman.repository;

import com.craftsman.entity.CustomCommunicationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomCommunicationLogRepository extends JpaRepository<CustomCommunicationLog, Long> {

    List<CustomCommunicationLog> findByOrderIdOrderByCreatedAtAsc(Long orderId);

    List<CustomCommunicationLog> findByRequirementIdOrderByCreatedAtAsc(Long requirementId);
}
