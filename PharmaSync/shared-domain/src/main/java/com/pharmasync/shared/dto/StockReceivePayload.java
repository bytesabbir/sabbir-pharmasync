package com.pharmasync.shared.dto;

import java.time.Instant;

public record StockReceivePayload(
        String branchId,
        String medicineId,
        String batchNumber,
        String expiryDateIso,
        int quantityUnits,
        String purchasePrice,
        String sellingPrice,
        Instant receivedAt
) {}
