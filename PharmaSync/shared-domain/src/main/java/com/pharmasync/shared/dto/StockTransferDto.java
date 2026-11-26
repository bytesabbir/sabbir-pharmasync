package com.pharmasync.shared.dto;

import com.pharmasync.shared.enums.TransferStatus;
import java.time.Instant;
import java.util.UUID;

public record StockTransferDto(
        UUID transferId,
        String sourceBranchId,
        String destinationBranchId,
        String medicineId,
        String batchNumber,
        int dispatchedQuantityUnits,
        Integer receivedQuantityUnits,
        TransferStatus status,
        Instant dispatchedAt,
        Instant receivedAt,
        String discrepancyNote
) {}
