package com.craftsman.repository;

import com.craftsman.entity.CustomOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomOrderRepository extends JpaRepository<CustomOrder, Long> {

    List<CustomOrder> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);

    List<CustomOrder> findByArtisanIdOrderByCreatedAtDesc(Long artisanId);

    List<CustomOrder> findByRequirementId(Long requirementId);
}
