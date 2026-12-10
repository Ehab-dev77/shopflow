package io.shopflow.order.web;

import io.shopflow.common.web.GatewayHeaderAuthenticationFilter.AuthenticatedUser;
import io.shopflow.order.dto.OrderResponse;
import io.shopflow.order.dto.PlaceOrderRequest;
import io.shopflow.order.dto.UpdateOrderStatusRequest;
import io.shopflow.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Orders", description = "Place, track and cancel orders")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "Place an order for the authenticated customer")
    @PostMapping
    public ResponseEntity<OrderResponse> place(@AuthenticationPrincipal AuthenticatedUser user,
                                               @Valid @RequestBody PlaceOrderRequest request) {
        OrderResponse order = orderService.placeOrder(user.id(), user.email(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    @Operation(summary = "List the authenticated customer's orders, newest first")
    @GetMapping
    public Page<OrderResponse> myOrders(@AuthenticationPrincipal AuthenticatedUser user,
                                        @RequestParam(defaultValue = "0") @Min(0) int page,
                                        @RequestParam(defaultValue = "20") @Min(1) int size) {
        return orderService.listForCustomer(user.id(), PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE)));
    }

    @Operation(summary = "Fetch one order; customers may only read their own")
    @GetMapping("/{orderNumber}")
    public OrderResponse getOne(@AuthenticationPrincipal AuthenticatedUser user,
                                @PathVariable String orderNumber) {
        return orderService.findForCustomer(orderNumber, user.id(), user.hasRole("ADMIN"));
    }

    @Operation(summary = "Cancel an order while it has not shipped")
    @PatchMapping("/{orderNumber}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal AuthenticatedUser user,
                                @PathVariable String orderNumber) {
        return orderService.cancel(orderNumber, user.id(), user.hasRole("ADMIN"));
    }

    @Operation(summary = "Move an order to another status (admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{orderNumber}/status")
    public OrderResponse updateStatus(@PathVariable String orderNumber,
                                      @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orderService.updateStatus(orderNumber, request.status());
    }
}
