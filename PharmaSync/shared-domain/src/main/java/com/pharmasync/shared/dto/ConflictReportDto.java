package com.pharmasync.shared.dto;

import com.pharmasync.shared.enums.ConflictType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ConflictReportDto(
        UUID conflictId,
        String branchId,
        ConflictType conflictType,
        String medicineId,
        String batchNumber,
        String referenceReceipt,
        int affectedUnits,
        BigDecimal financialDifference,
        String description,
        boolean resolved,
        Instant detectedAt
) {}
