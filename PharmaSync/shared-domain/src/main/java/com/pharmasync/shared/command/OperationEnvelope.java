package com.pharmasync.shared.command;

import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.SyncStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/**
 * Serializable command envelope transmitted between Branch Outbox and Head Office Sync API.
 */
public class OperationEnvelope implements BranchOperationCommand {
    @NotNull
    private UUID operationId;
    @NotBlank
    private String branchId;
    @NotNull
    private OperationType operationType;
    @NotBlank
    private String payloadJson;
    private long sequenceNumber;
    @NotNull
    private Instant occurredAt;
    private SyncStatus syncStatus = SyncStatus.PENDING;

    public OperationEnvelope() {
    }

    public OperationEnvelope(UUID operationId, String branchId, OperationType operationType,
                             String payloadJson, long sequenceNumber, Instant occurredAt) {
        this.operationId = operationId;
        this.branchId = branchId;
        this.operationType = operationType;
        this.payloadJson = payloadJson;
        this.sequenceNumber = sequenceNumber;
        this.occurredAt = occurredAt;
    }

    @Override
    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }

    @Override
    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    @Override
    public OperationType getOperationType() { return operationType; }
    public void setOperationType(OperationType operationType) { this.operationType = operationType; }

    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }

    @Override
    public long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(long sequenceNumber) { this.sequenceNumber = sequenceNumber; }

    @Override
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }

    public SyncStatus getSyncStatus() { return syncStatus; }
    public void setSyncStatus(SyncStatus syncStatus) { this.syncStatus = syncStatus; }
}
