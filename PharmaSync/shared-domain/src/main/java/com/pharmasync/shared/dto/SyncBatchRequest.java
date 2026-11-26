package com.pharmasync.shared.dto;

import com.pharmasync.shared.command.OperationEnvelope;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SyncBatchRequest(
        String branchId,
        String batchSyncId,
        long lastAckSequence,
        List<OperationEnvelope> operations
) {}
