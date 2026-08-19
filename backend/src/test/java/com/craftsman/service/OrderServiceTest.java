package com.craftsman.service;

import com.craftsman.dto.order.CreateOrderRequest;
import com.craftsman.entity.CartItem;
import com.craftsman.entity.Order;
import com.craftsman.entity.OrderItem;
import com.craftsman.entity.Product;
import com.craftsman.entity.User;
import com.craftsman.repository.CartItemRepository;
import com.craftsman.repository.OrderItemRepository;
import com.craftsman.repository.OrderRepository;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository,
                orderItemRepository,
                cartItemRepository,
                productRepository,
                userRepository,
                new ObjectMapper());
    }

    @Test
    void createOrder_splitsCartByArtisanAndPersistsReceiverDetails() {
        CartItem firstItem = CartItem.builder().userId(1L).productId(11L).quantity(2).build();
        CartItem secondItem = CartItem.builder().userId(1L).productId(12L).quantity(1).build();
        Product firstProduct = product(11L, 101L, "Bamboo basket", "12.50", "[\"basket.png\"]");
        Product secondProduct = product(12L, 202L, "Clay cup", "20.00", "not-json");
        User buyer = User.builder().id(1L).username("buyer").mobile("13800138000").build();
        User firstArtisan = User.builder().id(101L).username("artisan-a").build();
        User secondArtisan = User.builder().id(202L).username("artisan-b").build();
        CreateOrderRequest request = createRequest();
        AtomicLong nextId = new AtomicLong(1000L);

        when(cartItemRepository.findByUserId(1L)).thenReturn(List.of(firstItem, secondItem));
        when(productRepository.findById(11L)).thenReturn(Optional.of(firstProduct));
        when(productRepository.findById(12L)).thenReturn(Optional.of(secondProduct));
        when(userRepository.findById(1L)).thenReturn(Optional.of(buyer));
        when(userRepository.findById(101L)).thenReturn(Optional.of(firstArtisan));
        when(userRepository.findById(202L)).thenReturn(Optional.of(secondArtisan));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(nextId.getAndIncrement());
            return order;
        });

        List<OrderService.OrderDTO> orders = orderService.createOrder(1L, request);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        ArgumentCaptor<List<OrderItem>> itemCaptor = ArgumentCaptor.forClass(List.class);
        verify(orderRepository, org.mockito.Mockito.times(2)).save(orderCaptor.capture());
        verify(orderItemRepository, org.mockito.Mockito.times(2)).saveAll(itemCaptor.capture());
        verify(cartItemRepository).deleteByUserId(1L);

        assertThat(orders).hasSize(2);
        assertThat(orderCaptor.getAllValues())
                .extracting(Order::getTotalAmount)
                .containsExactlyInAnyOrder(new BigDecimal("25.00"), new BigDecimal("20.00"));
        assertThat(orderCaptor.getAllValues()).allSatisfy(order -> {
            assertThat(order.getStatus()).isEqualTo(Order.STATUS_PENDING_PAYMENT);
            assertThat(order.getReceiverName()).isEqualTo("Li Hua");
            assertThat(order.getReceiverPhone()).isEqualTo("13800138000");
            assertThat(order.getShippingAddress()).isEqualTo("1 Craftsman Road");
        });
        assertThat(itemCaptor.getAllValues().stream().flatMap(List::stream))
                .extracting(OrderItem::getProductImage)
                .containsExactlyInAnyOrder("basket.png", "");
    }

    @Test
    void createOrder_rejectsAnEmptyCartWithoutDeletingAnything() {
        when(cartItemRepository.findByUserId(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> orderService.createOrder(1L, createRequest()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Cart is empty");

        verify(cartItemRepository, never()).deleteByUserId(anyLong());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void shipOrder_updatesPaidOrderWithTrimmedLogisticsDetails() {
        Order order = Order.builder().id(10L).status(Order.STATUS_PAID).build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.existsByOrderIdAndArtisanId(10L, 101L)).thenReturn(true);

        orderService.shipOrder(10L, 101L, "artisan", " SF Express ", " SF123 ");

        assertThat(order.getStatus()).isEqualTo(Order.STATUS_SHIPPED);
        assertThat(order.getLogisticsCompany()).isEqualTo("SF Express");
        assertThat(order.getTrackingNo()).isEqualTo("SF123");
        assertThat(order.getShippedAt()).isNotNull();
        verify(orderRepository).save(order);
    }

    @Test
    void shipOrder_rejectsUnpaidOrdersBeforePersistingChanges() {
        Order order = Order.builder().id(10L).status(Order.STATUS_PENDING_PAYMENT).build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.existsByOrderIdAndArtisanId(10L, 101L)).thenReturn(true);

        assertThatThrownBy(() -> orderService.shipOrder(10L, 101L, "artisan", "SF", "SF123"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Only paid orders can be shipped");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void payOrder_rejectsAnotherConsumersOrder() {
        Order order = Order.builder().id(10L).status(Order.STATUS_PENDING_PAYMENT).build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.existsByIdAndUserId(10L, 99L)).thenReturn(false);

        assertThatThrownBy(() -> orderService.payOrder(10L, 99L, "consumer", "wechat"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("No permission to pay this order");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void confirmOrder_completesAnOwnedShippedOrder() {
        Order order = Order.builder().id(10L).status(Order.STATUS_SHIPPED).build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.existsByIdAndUserId(10L, 1L)).thenReturn(true);

        orderService.confirmOrder(10L, 1L, "consumer");

        assertThat(order.getStatus()).isEqualTo(Order.STATUS_COMPLETED);
        assertThat(order.getCompletedAt()).isNotNull();
        verify(orderRepository).save(order);
    }

    private CreateOrderRequest createRequest() {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setReceiverName("Li Hua");
        request.setReceiverPhone("13800138000");
        request.setShippingAddress("1 Craftsman Road");
        request.setRemark("Please handle with care");
        return request;
    }

    private Product product(Long id, Long artisanId, String name, String price, String images) {
        return Product.builder()
                .id(id)
                .artisanId(artisanId)
                .name(name)
                .priceMin(new BigDecimal(price))
                .mainImages(images)
                .build();
    }
}
