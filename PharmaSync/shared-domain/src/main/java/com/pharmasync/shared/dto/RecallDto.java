package com.pharmasync.shared.dto;

import java.time.Instant;

public record RecallDto(
        String recallId,
        String batchNumber,
        String medicineId,
        String reason,
        Instant recalledAt,
        String issuedBy
) {}
