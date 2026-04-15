package com.craftsman.service;

import com.craftsman.entity.UserAddress;
import com.craftsman.repository.UserAddressRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final UserAddressRepository userAddressRepository;

    public List<AddressDTO> getAddresses(Long userId) {
        return userAddressRepository.findByUserIdAndIsDeletedOrderByIsDefaultDescUpdatedAtDesc(userId, 0)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public AddressDTO createAddress(Long userId, Map<String, Object> body) {
        UserAddress address = UserAddress.builder()
                .userId(userId)
                .receiverName(requiredText(body.get("receiverName"), "receiverName"))
                .mobile(requiredText(body.get("mobile"), "mobile"))
                .region(optionalText(body.get("region")))
                .detailAddress(requiredText(body.get("detailAddress"), "detailAddress"))
                .postalCode(optionalText(body.get("postalCode")))
                .label(optionalText(body.get("label")))
                .build();

        boolean shouldDefault = Boolean.TRUE.equals(body.get("isDefault"))
                || userAddressRepository.countByUserIdAndIsDeleted(userId, 0) == 0;
        if (shouldDefault) {
            clearDefaultAddress(userId);
            address.setIsDefault(1);
        }

        return toDTO(userAddressRepository.save(address));
    }

    @Transactional
    public AddressDTO updateAddress(Long userId, Long addressId, Map<String, Object> body) {
        UserAddress address = getOwnedAddress(userId, addressId);

        address.setReceiverName(requiredText(body.get("receiverName"), "receiverName"));
        address.setMobile(requiredText(body.get("mobile"), "mobile"));
        address.setRegion(optionalText(body.get("region")));
        address.setDetailAddress(requiredText(body.get("detailAddress"), "detailAddress"));
        address.setPostalCode(optionalText(body.get("postalCode")));
        address.setLabel(optionalText(body.get("label")));

        if (Boolean.TRUE.equals(body.get("isDefault"))) {
            clearDefaultAddress(userId);
            address.setIsDefault(1);
        }

        return toDTO(userAddressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        UserAddress address = getOwnedAddress(userId, addressId);
        boolean wasDefault = address.getIsDefault() != null && address.getIsDefault() == 1;
        address.setIsDeleted(1);
        address.setIsDefault(0);
        userAddressRepository.save(address);

        if (wasDefault) {
            userAddressRepository.findByUserIdAndIsDeletedOrderByIsDefaultDescUpdatedAtDesc(userId, 0)
                    .stream()
                    .findFirst()
                    .ifPresent(next -> {
                        next.setIsDefault(1);
                        userAddressRepository.save(next);
                    });
        }
    }

    @Transactional
    public AddressDTO setDefaultAddress(Long userId, Long addressId) {
        UserAddress address = getOwnedAddress(userId, addressId);
        clearDefaultAddress(userId);
        address.setIsDefault(1);
        return toDTO(userAddressRepository.save(address));
    }

    public AddressSnapshot requireAddressForOrder(Long userId, Long addressId) {
        UserAddress address = addressId != null
                ? getOwnedAddress(userId, addressId)
                : userAddressRepository.findFirstByUserIdAndIsDefaultAndIsDeleted(userId, 1, 0)
                        .orElseThrow(() -> new RuntimeException("Please add a shipping address first"));

        return AddressSnapshot.builder()
                .receiverName(address.getReceiverName())
                .mobile(address.getMobile())
                .region(address.getRegion())
                .detailAddress(address.getDetailAddress())
                .postalCode(address.getPostalCode())
                .build();
    }

    private UserAddress getOwnedAddress(Long userId, Long addressId) {
        return userAddressRepository.findByIdAndUserIdAndIsDeleted(addressId, userId, 0)
                .orElseThrow(() -> new RuntimeException("Address not found"));
    }

    private void clearDefaultAddress(Long userId) {
        userAddressRepository.findByUserIdAndIsDeletedOrderByIsDefaultDescUpdatedAtDesc(userId, 0)
                .stream()
                .filter(address -> address.getIsDefault() != null && address.getIsDefault() == 1)
                .forEach(address -> {
                    address.setIsDefault(0);
                    userAddressRepository.save(address);
                });
    }

    private AddressDTO toDTO(UserAddress address) {
        return AddressDTO.builder()
                .id(address.getId().toString())
                .receiverName(address.getReceiverName())
                .mobile(address.getMobile())
                .region(address.getRegion())
                .detailAddress(address.getDetailAddress())
                .postalCode(address.getPostalCode())
                .label(address.getLabel())
                .isDefault(address.getIsDefault() != null && address.getIsDefault() == 1)
                .fullAddress(joinAddress(address.getRegion(), address.getDetailAddress()))
                .build();
    }

    private String joinAddress(String region, String detailAddress) {
        String safeRegion = region == null ? "" : region.trim();
        String safeDetail = detailAddress == null ? "" : detailAddress.trim();
        if (safeRegion.isEmpty()) {
            return safeDetail;
        }
        if (safeDetail.isEmpty()) {
            return safeRegion;
        }
        return safeRegion + " " + safeDetail;
    }

    private String requiredText(Object value, String field) {
        String text = optionalText(value);
        if (text == null || text.isBlank()) {
            throw new RuntimeException(field + " is required");
        }
        return text;
    }

    private String optionalText(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressDTO {
        private String id;
        private String receiverName;
        private String mobile;
        private String region;
        private String detailAddress;
        private String postalCode;
        private String label;
        private boolean isDefault;
        private String fullAddress;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressSnapshot {
        private String receiverName;
        private String mobile;
        private String region;
        private String detailAddress;
        private String postalCode;
    }
}
