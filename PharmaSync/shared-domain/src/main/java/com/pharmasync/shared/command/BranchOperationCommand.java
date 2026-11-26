package com.pharmasync.shared.command;

import com.pharmasync.shared.enums.OperationType;
import java.time.Instant;
import java.util.UUID;

/**
 * Command pattern interface representing a discrete, idempotent branch operation
 * suitable for offline logging and transactional outbox synchronization.
 */
public interface BranchOperationCommand {
    UUID getOperationId();
    String getBranchId();
    OperationType getOperationType();
    long getSequenceNumber();
    Instant getOccurredAt();
}
