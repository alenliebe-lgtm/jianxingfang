package com.craftsman.service;

import com.craftsman.entity.*;
import com.craftsman.repository.*;
import com.craftsman.dto.product.OrderDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
public class OrderServiceSecurityTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @Mock
    private UserService userService;

    @InjectMocks
    private OrderService orderService;

    private Order testOrder;
    private Product testProduct;
    private User consumerUser;
    private User artisanUser;
    private OrderItem testOrderItem;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // 创建测试用户
        consumerUser = new User();
        consumerUser.setId(1L);
        consumerUser.setRoleName("consumer");

        artisanUser = new User();
        artisanUser.setId(2L);
        artisanUser.setRoleName("artisan");

        // 创建测试商品
        testProduct = new Product();
        testProduct.setId(1L);
        testProduct.setArtisanId(2L); // 商品属于匠人2

        // 创建测试订单
        testOrder = new Order();
        testOrder.setId(1L);
        testOrder.setUserId(1L); // 订单属于消费者1
        testOrder.setStatus(Order.STATUS_PAID);

        // 创建订单项
        testOrderItem = new OrderItem();
        testOrderItem.setOrderId(1L);
        testOrderItem.setProductId(1L);
    }

    @Test
    void testShipOrder_WhenUserIsOriginalArtisan_ShouldSucceed() {
        // 准备：用户2（匠人）尝试发货属于自己的商品的订单
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));
        when(orderRepository.save(any(Order.class))).thenReturn(testOrder);

        // 执行：匠人2（商品所有者）尝试发货
        assertDoesNotThrow(() -> {
            orderService.shipOrder(1L, 2L, "artisan");
        });

        // 验证
        verify(orderRepository).save(any(Order.class));
        verify(orderEventPublisher).publishMallOrderEvent("ORDER_SHIPPED", any(Order.class), eq(2L), eq("artisan"));
    }

    @Test
    void testShipOrder_WhenUserIsNotOriginalArtisan_ShouldFail() {
        // 准备：用户1（原消费者，现在转换为匠人）尝试发货不属于自己的商品的订单
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));

        // 执行：用户1（不是商品所有者）尝试发货，应该抛出异常
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            orderService.shipOrder(1L, 1L, "artisan");
        });

        // 验证
        assertEquals("No permission to ship this order", exception.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
        verify(orderEventPublisher, never()).publishMallOrderEvent(anyString(), any(Order.class), anyLong(), anyString());
    }

    @Test
    void testShipOrder_WhenUserRoleIsNotArtisan_ShouldFail() {
        // 准备
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));

        // 执行：消费者尝试发货，应该抛出异常
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            orderService.shipOrder(1L, 1L, "consumer");
        });

        // 验证：由于角色验证在前，这里会先抛出角色验证异常
        assertTrue(exception.getMessage().contains("Permission denied") || exception.getMessage().contains("No permission"));
    }

    @Test
    void testShipOrder_WhenMultipleProductsFromDifferentArtisans_ShouldFail() {
        // 准备：订单包含多个商品，属于不同的匠人
        OrderItem item2 = new OrderItem();
        item2.setOrderId(1L);
        item2.setProductId(2L);

        Product product2 = new Product();
        product2.setId(2L);
        product2.setArtisanId(3L); // 第二个商品属于匠人3

        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderId(1L)).thenReturn(Arrays.asList(testOrderItem, item2));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product2));

        // 执行：匠人2尝试发货包含其他匠人商品的订单
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            orderService.shipOrder(1L, 2L, "artisan");
        });

        // 验证
        assertEquals("No permission to ship this order", exception.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
    }
}