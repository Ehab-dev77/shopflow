package io.shopflow.order.service;

import io.shopflow.order.client.ProductServiceUnavailableException;
import io.shopflow.order.client.ProductStockClient;
import io.shopflow.order.client.ReserveStockRequest;
import io.shopflow.order.client.StockCheckRequest;
import io.shopflow.order.client.StockCheckResponse;
import io.shopflow.order.domain.Order;
import io.shopflow.order.domain.OrderRepository;
import io.shopflow.order.dto.OrderResponse;
import io.shopflow.order.dto.PlaceOrderRequest;
import io.shopflow.order.messaging.OrderEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {

    @Mock
    private OrderRepository orders;

    @Mock
    private ProductStockClient stockClient;

    @Mock
    private OrderEventPublisher eventPublisher;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:15:30Z"), ZoneOffset.UTC);
        orderService = new OrderService(
                orders, stockClient, new OrderNumberGenerator(fixedClock), eventPublisher);

        when(orders.existsByOrderNumber(any())).thenReturn(false);
        when(orders.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("an order is priced from the catalogue, not from the request")
    void pricesComeFromCatalogue() {
        when(stockClient.checkStock(any())).thenReturn(availableResponse());

        OrderResponse response = orderService.placeOrder(1L, "ahmed@example.com",
                new PlaceOrderRequest(
                        List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 2)),
                        "12 Fouad Street, Alexandria"));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo(new BigDecimal("25000.00"));
        assertThat(response.totalAmount()).isEqualByComparingTo(new BigDecimal("50000.00"));
        assertThat(response.status()).isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("stock is reserved for exactly the lines that were ordered")
    void reservesOrderedLines() {
        when(stockClient.checkStock(any())).thenReturn(availableResponse());

        orderService.placeOrder(1L, "ahmed@example.com", new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 2)),
                "12 Fouad Street, Alexandria"));

        ArgumentCaptor<ReserveStockRequest> captor = ArgumentCaptor.forClass(ReserveStockRequest.class);
        verify(stockClient).reserveStock(captor.capture());

        assertThat(captor.getValue().lines()).hasSize(1);
        assertThat(captor.getValue().lines().get(0).sku()).isEqualTo("SKU-LAPTOP");
        assertThat(captor.getValue().lines().get(0).quantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("two lines for the same SKU are summed before the stock check")
    void mergesDuplicateSkus() {
        when(stockClient.checkStock(any())).thenReturn(availableResponse());

        orderService.placeOrder(1L, "ahmed@example.com", new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 1),
                        new PlaceOrderRequest.Line("SKU-LAPTOP", 1)),
                "12 Fouad Street, Alexandria"));

        ArgumentCaptor<StockCheckRequest> captor = ArgumentCaptor.forClass(StockCheckRequest.class);
        verify(stockClient).checkStock(captor.capture());

        assertThat(captor.getValue().lines())
                .as("the two lines must be checked as a single quantity of 2")
                .hasSize(1);
        assertThat(captor.getValue().lines().get(0).quantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("an out-of-stock line aborts the order before anything is written")
    void outOfStockAbortsOrder() {
        when(stockClient.checkStock(any())).thenReturn(new StockCheckResponse(false, List.of(
                new StockCheckResponse.Line("SKU-LAPTOP", "Laptop", 5, 2, false,
                        new BigDecimal("25000.00"), "EGP"))));

        assertThatThrownBy(() -> orderService.placeOrder(1L, "ahmed@example.com",
                new PlaceOrderRequest(
                        List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 5)),
                        "12 Fouad Street, Alexandria")))
                .isInstanceOf(OutOfStockException.class)
                .hasMessageContaining("Only 2 item(s)");

        verify(orders, never()).save(any());
        verify(stockClient, never()).reserveStock(any());
        verify(eventPublisher, never()).publishOrderPlaced(any());
    }

    @Test
    @DisplayName("an unknown SKU is reported as a bad request, not as out of stock")
    void unknownSkuIsDistinguished() {
        when(stockClient.checkStock(any())).thenReturn(new StockCheckResponse(false, List.of(
                new StockCheckResponse.Line("SKU-GHOST", null, 1, 0, false, null, null))));

        assertThatThrownBy(() -> orderService.placeOrder(1L, "ahmed@example.com",
                new PlaceOrderRequest(
                        List.of(new PlaceOrderRequest.Line("SKU-GHOST", 1)),
                        "12 Fouad Street, Alexandria")))
                .isInstanceOf(UnknownProductException.class);

        verify(orders, never()).save(any());
    }

    @Test
    @DisplayName("when the catalogue is unreachable the order fails rather than being guessed")
    void catalogueDownFailsOrder() {
        when(stockClient.checkStock(any()))
                .thenThrow(new ProductServiceUnavailableException("verify stock availability",
                        new RuntimeException("connection refused")));

        assertThatThrownBy(() -> orderService.placeOrder(1L, "ahmed@example.com",
                new PlaceOrderRequest(
                        List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 1)),
                        "12 Fouad Street, Alexandria")))
                .isInstanceOf(ProductServiceUnavailableException.class);

        verify(orders, never()).save(any());
    }

    @Test
    @DisplayName("the generated order number is dated and unique-looking")
    void generatesReadableOrderNumber() {
        when(stockClient.checkStock(any())).thenReturn(availableResponse());

        OrderResponse response = orderService.placeOrder(1L, "ahmed@example.com",
                new PlaceOrderRequest(
                        List.of(new PlaceOrderRequest.Line("SKU-LAPTOP", 1)),
                        "12 Fouad Street, Alexandria"));

        assertThat(response.orderNumber()).matches("SF-20261210-[0-9A-F]{6}");
    }

    private StockCheckResponse availableResponse() {
        return new StockCheckResponse(true, List.of(
                new StockCheckResponse.Line("SKU-LAPTOP", "Laptop", 2, 10, true,
                        new BigDecimal("25000.00"), "EGP")));
    }
}
