package com.pharmasync.shared.dto;

import com.pharmasync.shared.enums.UnitLevel;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SaleItemDto(
        @NotBlank String medicineId,
        String batchNumber,
        @NotNull UnitLevel unitLevel,
        @Min(1) int requestedQuantity,
        int baseUnitsDeducted,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {}
