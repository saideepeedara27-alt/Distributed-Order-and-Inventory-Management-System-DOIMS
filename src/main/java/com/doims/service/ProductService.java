package com.doims.service;

import com.doims.dto.AdjustStockRequest;
import com.doims.dto.CreateProductRequest;
import com.doims.dto.ProductResponse;
import com.doims.dto.StockResponse;
import com.doims.entity.Product;
import com.doims.exception.ConflictException;
import com.doims.exception.InvalidOperationException;
import com.doims.exception.NotFoundException;
import com.doims.repository.ProductRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final StockCacheService stockCacheService;

    public ProductService(ProductRepository productRepository, StockCacheService stockCacheService) {
        this.productRepository = productRepository;
        this.stockCacheService = stockCacheService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts() {
        return productRepository.findAll().stream()
            .sorted(Comparator.comparing(Product::getId))
            .map(ProductResponse::from)
            .toList();
    }

    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw new ConflictException("SKU %s already exists".formatted(request.sku()));
        }

        Product product = productRepository.save(new Product(
            request.sku().trim(),
            request.name().trim(),
            request.stock()
        ));
        stockCacheService.refresh(product);
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse adjustStock(Long productId, AdjustStockRequest request) {
        int delta = request.delta();
        if (delta == 0) {
            throw new InvalidOperationException("Stock adjustment delta must not be zero");
        }

        int updated = productRepository.adjustStock(productId, delta, Instant.now());
        if (updated == 0) {
            if (!productRepository.existsById(productId)) {
                throw new NotFoundException("Product %d was not found".formatted(productId));
            }
            throw new InvalidOperationException("Stock adjustment would make inventory negative");
        }

        Product product = findProduct(productId);
        stockCacheService.refresh(product);
        return ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    public StockResponse getStock(Long productId) {
        Product product = findProduct(productId);
        Integer cachedStock = stockCacheService.getCachedStock(productId).orElse(null);
        return new StockResponse(product.getId(), product.getSku(), product.getName(), product.getStock(), cachedStock);
    }

    @Transactional(readOnly = true)
    public Product findProduct(Long productId) {
        return productRepository.findById(productId)
            .orElseThrow(() -> new NotFoundException("Product %d was not found".formatted(productId)));
    }
}
