package com.pharmasync.shared.dto;

import com.pharmasync.shared.enums.BatchStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BatchDto(
        String batchNumber,
        String medicineId,
        String branchId,
        LocalDate expiryDate,
        int quantityUnits,
        BigDecimal purchasePrice,
        BigDecimal sellingPrice,
        BatchStatus status
) {}
