package io.shopflow.product.web;

import io.shopflow.product.dto.ReserveStockRequest;
import io.shopflow.product.dto.StockCheckRequest;
import io.shopflow.product.dto.StockCheckResponse;
import io.shopflow.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service endpoints used by {@code order-service}. They are deliberately under
 * {@code /internal} and are not routed by the gateway, so no external client can reach them.
 */
@Tag(name = "Internal stock", description = "Service-to-service stock operations")
@RestController
@RequestMapping("/internal/stock")
public class InternalStockController {

    private final ProductService productService;

    public InternalStockController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "Check availability and current prices for a set of lines")
    @PostMapping("/check")
    public StockCheckResponse check(@Valid @RequestBody StockCheckRequest request) {
        return productService.checkStock(request);
    }

    @Operation(summary = "Commit a stock decrement for a confirmed order")
    @PostMapping("/reserve")
    public ResponseEntity<Void> reserve(@Valid @RequestBody ReserveStockRequest request) {
        productService.reserveStock(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Return stock after a cancelled order")
    @PostMapping("/release")
    public ResponseEntity<Void> release(@Valid @RequestBody ReserveStockRequest request) {
        productService.releaseStock(request);
        return ResponseEntity.noContent().build();
    }
}
