package com.craftsman.service;

import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.Product;
import com.craftsman.mq.OrderEventPublisher;
import com.craftsman.repository.CartItemRepository;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceSecurityTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @Mock
    private AddressService addressService;

    @InjectMocks
    private OrderService orderService;

    private Order testOrder;
    private Product testProduct;
    private OrderItem testOrderItem;

    @BeforeEach
    void setUp() {
        testProduct = new Product();
        testProduct.setId(1L);
        testProduct.setArtisanId(2L);

        testOrder = new Order();
        testOrder.setId(1L);
        testOrder.setUserId(1L);
        testOrder.setStatus(Order.STATUS_PAID);

        testOrderItem = new OrderItem();
        testOrderItem.setOrderId(1L);
        testOrderItem.setProductId(1L);
    }

    @Test
    void testShipOrder_WhenUserIsOriginalArtisan_ShouldSucceed() {
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));
        when(orderRepository.existsByOrderIdAndArtisanId(1L, 2L)).thenReturn(true);
        when(orderRepository.save(any(Order.class))).thenReturn(testOrder);

        assertDoesNotThrow(() -> orderService.shipOrder(1L, 2L, "artisan"));

        verify(orderRepository).save(any(Order.class));
        verify(orderEventPublisher).publishMallOrderEvent(eq("ORDER_SHIPPED"), any(Order.class), eq(2L), eq("artisan"));
    }

    @Test
    void testShipOrder_WhenUserIsNotOriginalArtisan_ShouldFail() {
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> orderService.shipOrder(1L, 1L, "artisan"));

        assertEquals("No permission to ship this order", exception.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
        verify(orderEventPublisher, never()).publishMallOrderEvent(anyString(), any(Order.class), anyLong(), anyString());
    }

    @Test
    void testShipOrder_WhenUserRoleIsNotArtisan_ShouldFail() {
        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> orderService.shipOrder(1L, 1L, "consumer"));

        assertTrue(exception.getMessage().contains("No permission"));
    }

    @Test
    void testShipOrder_WhenMultipleProductsFromDifferentArtisans_ShouldFail() {
        OrderItem item2 = new OrderItem();
        item2.setOrderId(1L);
        item2.setProductId(2L);

        Product product2 = new Product();
        product2.setId(2L);
        product2.setArtisanId(3L);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem, item2));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product2));

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> orderService.shipOrder(1L, 2L, "artisan"));

        assertEquals("No permission to ship this order", exception.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
    }
}
