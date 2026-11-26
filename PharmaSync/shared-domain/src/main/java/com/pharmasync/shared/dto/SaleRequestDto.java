package com.pharmasync.shared.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SaleRequestDto(
        UUID saleId,
        String receiptNumber,
        @NotBlank String branchId,
        String cashierUsername,
        Instant soldAt,
        @NotEmpty @Valid List<SaleItemDto> items,
        @Valid PrescriptionDto prescription,
        BigDecimal totalAmount
) {}
