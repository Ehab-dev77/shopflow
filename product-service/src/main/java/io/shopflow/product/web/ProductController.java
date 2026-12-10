package io.shopflow.product.web;

import io.shopflow.product.dto.CreateProductRequest;
import io.shopflow.product.dto.ProductResponse;
import io.shopflow.product.dto.UpdateProductRequest;
import io.shopflow.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Products", description = "Browse the catalogue; administrators can manage it")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "List active products, optionally filtered by category or search term")
    @GetMapping
    public Page<ProductResponse> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {

        Sort sort = Sort.by("desc".equalsIgnoreCase(direction)
                ? Sort.Direction.DESC
                : Sort.Direction.ASC, sortBy);

        // Capping the page size stops a client asking for the whole catalogue in one request.
        return productService.list(category, search, PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE), sort));
    }

    @Operation(summary = "Fetch one product by SKU")
    @GetMapping("/{sku}")
    public ProductResponse getBySku(@PathVariable String sku) {
        return productService.findBySku(sku);
    }

    @Operation(summary = "Create a product (admin only)")
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request));
    }

    @Operation(summary = "Update a product's details (admin only)")
    @PutMapping("/{sku}")
    public ProductResponse update(@PathVariable String sku,
                                  @Valid @RequestBody UpdateProductRequest request) {
        return productService.update(sku, request);
    }

    @Operation(summary = "Set a product's stock level (admin only)")
    @PatchMapping("/{sku}/stock")
    public ProductResponse adjustStock(@PathVariable String sku,
                                       @RequestParam @Min(0) int quantity) {
        return productService.adjustStock(sku, quantity);
    }

    @Operation(summary = "Deactivate a product so it no longer appears in the catalogue (admin only)")
    @DeleteMapping("/{sku}")
    public ResponseEntity<Void> deactivate(@PathVariable String sku) {
        productService.deactivate(sku);
        return ResponseEntity.noContent().build();
    }
}
