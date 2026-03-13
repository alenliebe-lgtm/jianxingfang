package com.craftsman.service;

import com.craftsman.dto.product.ProductDTO;
import com.craftsman.entity.CartItem;
import com.craftsman.repository.CartItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final ProductService productService;

    public List<CartItemDTO> getCart(Long userId) {
        List<CartItem> items = cartItemRepository.findByUserId(userId);
        return items.stream().map(item -> {
            ProductDTO product = productService.getProductById(item.getProductId()).orElse(null);
            return CartItemDTO.builder()
                    .id(item.getId().toString())
                    .product(product)
                    .quantity(item.getQuantity())
                    .build();
        }).filter(dto -> dto.getProduct() != null).toList();
    }

    @Transactional
    public void addToCart(Long userId, Long productId) {
        Optional<CartItem> existing = cartItemRepository.findByUserIdAndProductId(userId, productId);

        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(item.getQuantity() + 1);
            cartItemRepository.save(item);
        } else {
            CartItem item = CartItem.builder()
                    .userId(userId)
                    .productId(productId)
                    .quantity(1)
                    .build();
            cartItemRepository.save(item);
        }
    }

    @Transactional
    public void updateQuantity(Long userId, Long itemId, Integer delta) {
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));

        if (!item.getUserId().equals(userId)) {
            throw new RuntimeException("No permission to modify this cart item");
        }

        int newQuantity = item.getQuantity() + delta;
        if (newQuantity <= 0) {
            cartItemRepository.delete(item);
        } else {
            item.setQuantity(newQuantity);
            cartItemRepository.save(item);
        }
    }

    @Transactional
    public void removeFromCart(Long userId, Long itemId) {
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));

        if (!item.getUserId().equals(userId)) {
            throw new RuntimeException("No permission to remove this cart item");
        }

        cartItemRepository.delete(item);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteByUserId(userId);
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CartItemDTO {
        private String id;
        private ProductDTO product;
        private Integer quantity;
    }
}
