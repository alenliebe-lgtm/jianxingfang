package com.craftsman.repository;

import com.craftsman.entity.UserAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAddressRepository extends JpaRepository<UserAddress, Long> {

    List<UserAddress> findByUserIdAndIsDeletedOrderByIsDefaultDescUpdatedAtDesc(Long userId, Integer isDeleted);

    Optional<UserAddress> findByIdAndUserIdAndIsDeleted(Long id, Long userId, Integer isDeleted);

    Optional<UserAddress> findFirstByUserIdAndIsDefaultAndIsDeleted(Long userId, Integer isDefault, Integer isDeleted);

    long countByUserIdAndIsDeleted(Long userId, Integer isDeleted);
}
