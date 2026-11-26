package com.pharmasync.shared.dto;

import java.time.Instant;

public record StockAdjustmentPayload(
        String branchId,
        String medicineId,
        String batchNumber,
        int deltaUnits,
        String reason,
        String adjustedBy,
        Instant adjustedAt
) {}
