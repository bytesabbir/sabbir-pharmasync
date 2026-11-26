package com.pharmasync.shared.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SyncBatchResponse(
        String branchId,
        String batchSyncId,
        List<UUID> acknowledgedOperationIds,
        List<UUID> duplicateOperationIds,
        long highestAckSequence,
        List<ConflictReportDto> conflictsDetected,
        Instant serverTimestamp
) {}
