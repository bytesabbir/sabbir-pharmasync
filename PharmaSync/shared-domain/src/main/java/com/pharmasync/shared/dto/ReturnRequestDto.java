package com.pharmasync.shared.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReturnRequestDto(
        UUID returnId,
        String branchId,
        String receiptNumber,
        String medicineId,
        String batchNumber,
        int returnedBaseUnits,
        BigDecimal refundAmount,
        String reason,
        Instant returnedAt
) {}
