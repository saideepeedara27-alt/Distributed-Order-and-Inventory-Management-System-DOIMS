package com.doims.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record CreateProductRequest(
    @NotBlank String sku,
    @NotBlank String name,
    @PositiveOrZero int stock
) {
}
