package com.doims.controller;

import com.doims.dto.AdjustStockRequest;
import com.doims.dto.CreateProductRequest;
import com.doims.dto.ProductResponse;
import com.doims.dto.StockResponse;
import com.doims.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductResponse> listProducts() {
        return productService.listProducts();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(@Valid @RequestBody CreateProductRequest request) {
        return productService.createProduct(request);
    }

    @GetMapping("/{productId}/stock")
    public StockResponse getStock(@PathVariable Long productId) {
        return productService.getStock(productId);
    }

    @PatchMapping("/{productId}/stock")
    public ProductResponse adjustStock(
        @PathVariable Long productId,
        @Valid @RequestBody AdjustStockRequest request
    ) {
        return productService.adjustStock(productId, request);
    }
}
