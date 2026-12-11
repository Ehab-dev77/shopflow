package io.shopflow.product.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.shopflow.common.web.GatewayHeaderAuthenticationFilter;
import io.shopflow.product.domain.Product;
import io.shopflow.product.domain.ProductRepository;
import io.shopflow.product.dto.CreateProductRequest;
import io.shopflow.product.dto.ReserveStockRequest;
import io.shopflow.product.dto.StockCheckRequest;
import io.shopflow.product.dto.UpdateProductRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository products;

    @BeforeEach
    void seed() {
        products.deleteAll();
        products.save(Product.create("TEST-LAPTOP-1", "Test Laptop", "A laptop for tests",
                new BigDecimal("25000.00"), "EGP", 5, "laptops"));
        products.save(Product.create("TEST-PHONE-1", "Test Phone", "A phone for tests",
                new BigDecimal("9000.00"), "EGP", 0, "phones"));
    }

    @Test
    @DisplayName("GET /api/products is public and returns a page of active products")
    void listIsPublic() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("GET /api/products filters by category")
    void listFiltersByCategory() throws Exception {
        mockMvc.perform(get("/api/products").param("category", "laptops"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("TEST-LAPTOP-1"));
    }

    @Test
    @DisplayName("GET /api/products/{sku} returns the product and marks it out of stock when empty")
    void getBySkuReportsStockFlag() throws Exception {
        mockMvc.perform(get("/api/products/TEST-PHONE-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(0))
                .andExpect(jsonPath("$.inStock").value(false));
    }

    @Test
    @DisplayName("an unknown SKU returns 404 with a machine-readable code")
    void unknownSkuReturns404() throws Exception {
        mockMvc.perform(get("/api/products/DOES-NOT-EXIST"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    @DisplayName("creating a product without an admin role is forbidden")
    void createRequiresAdmin() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "customer@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_CUSTOMER")
                        .content(objectMapper.writeValueAsString(newProductRequest("NEW-SKU-1"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("creating a product without any identity is unauthorised")
    void createRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newProductRequest("NEW-SKU-2"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("an admin can create a product")
    void adminCanCreate() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN")
                        .content(objectMapper.writeValueAsString(newProductRequest("NEW-SKU-3"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("NEW-SKU-3"));

        assertThat(products.existsBySku("NEW-SKU-3")).isTrue();
    }

    @Test
    @DisplayName("a duplicate SKU is rejected with 409")
    void duplicateSkuRejected() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN")
                        .content(objectMapper.writeValueAsString(newProductRequest("TEST-LAPTOP-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_SKU"));
    }

    @Test
    @DisplayName("an invalid price is rejected with a field error")
    void invalidPriceRejected() throws Exception {
        CreateProductRequest request = new CreateProductRequest(
                "BAD-PRICE-1", "Bad price", "", new BigDecimal("0.00"), "EGP", 1, "testing");

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.price").exists());
    }

    @Test
    @DisplayName("an admin can update details and adjust stock")
    void adminCanUpdateAndAdjustStock() throws Exception {
        mockMvc.perform(put("/api/products/TEST-LAPTOP-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN")
                        .content(objectMapper.writeValueAsString(new UpdateProductRequest(
                                "Renamed Laptop", "Updated description",
                                new BigDecimal("26500.00"), "laptops"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed Laptop"))
                .andExpect(jsonPath("$.price").value(26500.00));

        mockMvc.perform(patch("/api/products/TEST-LAPTOP-1/stock")
                        .param("quantity", "42")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(42));
    }

    @Test
    @DisplayName("a deactivated product disappears from the catalogue listing")
    void deactivatedProductIsHidden() throws Exception {
        mockMvc.perform(delete("/api/products/TEST-PHONE-1")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    @DisplayName("the internal stock check reports availability and the authoritative price")
    void stockCheckReportsAvailability() throws Exception {
        StockCheckRequest request = new StockCheckRequest(List.of(
                new StockCheckRequest.Line("TEST-LAPTOP-1", 2),
                new StockCheckRequest.Line("TEST-PHONE-1", 1)));

        mockMvc.perform(post("/internal/stock/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allAvailable").value(false))
                .andExpect(jsonPath("$.lines[0].sufficient").value(true))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(25000.00))
                .andExpect(jsonPath("$.lines[1].sufficient").value(false));
    }

    @Test
    @DisplayName("reserving stock decrements it, and a short line rolls the whole reservation back")
    void reservationIsAtomic() throws Exception {
        ReserveStockRequest good = new ReserveStockRequest("ORD-1",
                List.of(new ReserveStockRequest.Line("TEST-LAPTOP-1", 2)));

        mockMvc.perform(post("/internal/stock/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(good)))
                .andExpect(status().isNoContent());

        assertThat(products.findBySku("TEST-LAPTOP-1").orElseThrow().getStockQuantity()).isEqualTo(3);

        // One line fits, the other does not: nothing at all may be deducted.
        ReserveStockRequest mixed = new ReserveStockRequest("ORD-2", List.of(
                new ReserveStockRequest.Line("TEST-LAPTOP-1", 1),
                new ReserveStockRequest.Line("TEST-PHONE-1", 1)));

        mockMvc.perform(post("/internal/stock/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mixed)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_STOCK"));

        assertThat(products.findBySku("TEST-LAPTOP-1").orElseThrow().getStockQuantity())
                .as("the laptop line must have been rolled back with the phone line")
                .isEqualTo(3);
    }

    private CreateProductRequest newProductRequest(String sku) {
        return new CreateProductRequest(sku, "A product", "Description",
                new BigDecimal("1500.00"), "EGP", 10, "testing");
    }
}
