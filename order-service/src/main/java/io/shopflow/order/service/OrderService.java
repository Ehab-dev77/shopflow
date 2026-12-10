package io.shopflow.order.service;

import io.shopflow.order.client.ProductStockClient;
import io.shopflow.order.client.ReserveStockRequest;
import io.shopflow.order.client.StockCheckRequest;
import io.shopflow.order.client.StockCheckResponse;
import io.shopflow.order.domain.Order;
import io.shopflow.order.domain.OrderNotFoundException;
import io.shopflow.order.domain.OrderRepository;
import io.shopflow.order.domain.OrderStatus;
import io.shopflow.order.dto.OrderResponse;
import io.shopflow.order.dto.PlaceOrderRequest;
import io.shopflow.order.messaging.OrderEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final ProductStockClient stockClient;
    private final OrderNumberGenerator orderNumberGenerator;
    private final OrderEventPublisher eventPublisher;

    public OrderService(OrderRepository orders,
                        ProductStockClient stockClient,
                        OrderNumberGenerator orderNumberGenerator,
                        OrderEventPublisher eventPublisher) {
        this.orders = orders;
        this.stockClient = stockClient;
        this.orderNumberGenerator = orderNumberGenerator;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Places an order for the authenticated customer.
     *
     * <p>Sequence: ask the catalogue what is available and at what price, write the order using
     * those prices, then commit the stock reservation. Prices come from {@code product-service}
     * and never from the client, so a tampered request cannot change what is charged.
     *
     * @throws UnknownProductException if a SKU does not exist
     * @throws OutOfStockException     if a line cannot be fulfilled
     */
    @Transactional
    public OrderResponse placeOrder(Long customerId, String customerEmail, PlaceOrderRequest request) {
        List<PlaceOrderRequest.Line> requestedLines = mergeDuplicateSkus(request.items());

        StockCheckResponse stock = stockClient.checkStock(new StockCheckRequest(
                requestedLines.stream()
                        .map(line -> new StockCheckRequest.Line(line.sku(), line.quantity()))
                        .toList()));

        rejectIfAnyLineCannotBeFulfilled(stock);

        Map<String, StockCheckResponse.Line> priced = stock.lines().stream()
                .collect(Collectors.toMap(StockCheckResponse.Line::sku, Function.identity()));

        Order order = Order.place(
                uniqueOrderNumber(),
                customerId,
                customerEmail,
                request.shippingAddress().trim(),
                stock.currency());

        for (PlaceOrderRequest.Line line : requestedLines) {
            StockCheckResponse.Line quote = priced.get(line.sku());
            order.addItem(quote.sku(), quote.productName(), line.quantity(), quote.unitPrice());
        }

        Order saved = orders.save(order);

        // Reserve only after the order row exists, so a reservation is never orphaned.
        stockClient.reserveStock(new ReserveStockRequest(
                saved.getOrderNumber(),
                saved.getItems().stream()
                        .map(item -> new ReserveStockRequest.Line(item.getSku(), item.getQuantity()))
                        .toList()));

        publishAfterCommit(saved);

        log.info("Placed order {} for customer {} totalling {} {}",
                saved.getOrderNumber(), customerId, saved.getTotalAmount(), saved.getCurrency());

        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse findForCustomer(String orderNumber, Long customerId, boolean isAdmin) {
        Order order = orders.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));

        if (!isAdmin && !order.belongsTo(customerId)) {
            // Deliberately a 403 rather than a 404: the caller is authenticated, just not entitled.
            throw new OrderAccessDeniedException(orderNumber);
        }
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> listForCustomer(Long customerId, Pageable pageable) {
        return orders.findByCustomerIdOrderByPlacedAtDesc(customerId, pageable)
                .map(OrderResponse::from);
    }

    /** Admin-driven status change, for example CONFIRMED to PROCESSING. */
    @Transactional
    public OrderResponse updateStatus(String orderNumber, OrderStatus newStatus) {
        Order order = orders.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));

        order.transitionTo(newStatus);

        if (newStatus == OrderStatus.CANCELLED) {
            releaseStockFor(order);
        }

        log.info("Order {} moved to {}", orderNumber, newStatus);
        return OrderResponse.from(order);
    }

    /** Customer-driven cancellation; allowed only while the order has not shipped. */
    @Transactional
    public OrderResponse cancel(String orderNumber, Long customerId, boolean isAdmin) {
        Order order = orders.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));

        if (!isAdmin && !order.belongsTo(customerId)) {
            throw new OrderAccessDeniedException(orderNumber);
        }

        order.transitionTo(OrderStatus.CANCELLED);
        releaseStockFor(order);

        log.info("Order {} cancelled", orderNumber);
        return OrderResponse.from(order);
    }

    /**
     * Two lines for the same SKU would each be checked against the full stock level and could
     * both pass while together exceeding it, so they are summed into one line first.
     */
    private List<PlaceOrderRequest.Line> mergeDuplicateSkus(List<PlaceOrderRequest.Line> lines) {
        Map<String, Integer> totals = new java.util.LinkedHashMap<>();
        for (PlaceOrderRequest.Line line : lines) {
            totals.merge(line.sku().trim(), line.quantity(), Integer::sum);
        }
        return totals.entrySet().stream()
                .map(entry -> new PlaceOrderRequest.Line(entry.getKey(), entry.getValue()))
                .toList();
    }

    private void rejectIfAnyLineCannotBeFulfilled(StockCheckResponse stock) {
        StockCheckResponse.Line problem = stock.firstUnavailable().orElse(null);
        if (problem == null) {
            return;
        }
        if (problem.unknownProduct()) {
            throw new UnknownProductException(problem.sku());
        }
        throw new OutOfStockException(problem.sku(), problem.requested(), problem.available());
    }

    private String uniqueOrderNumber() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = orderNumberGenerator.next();
            if (!orders.existsByOrderNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique order number after 5 attempts");
    }

    private void releaseStockFor(Order order) {
        stockClient.releaseStock(new ReserveStockRequest(
                order.getOrderNumber(),
                order.getItems().stream()
                        .map(item -> new ReserveStockRequest.Line(item.getSku(), item.getQuantity()))
                        .toList()));
    }

    /**
     * Publishing inside the transaction would announce an order that a later rollback erases, so
     * the event is sent only once the commit has actually happened.
     */
    private void publishAfterCommit(Order order) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            eventPublisher.publishOrderPlaced(order);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventPublisher.publishOrderPlaced(order);
            }
        });
    }
}
