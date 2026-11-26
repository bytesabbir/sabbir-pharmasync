package com.pharmasync.headoffice.entity;

import com.pharmasync.shared.enums.OperationType;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sync_acknowledgements", indexes = {
        @Index(name = "idx_ack_branch_seq", columnList = "branchId, sequenceNumber")
})
public class SyncAcknowledgementEntity {
    @Id
    private UUID operationId;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private OperationType operationType;

    @Column(nullable = false)
    private long sequenceNumber;

    @Lob
    @Column(nullable = false)
    private String payloadJson;

    @Column(nullable = false)
    private Instant occurredAt;

    @Column(nullable = false)
    private Instant acknowledgedAt;

    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public OperationType getOperationType() { return operationType; }
    public void setOperationType(OperationType operationType) { this.operationType = operationType; }

    public long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(long sequenceNumber) { this.sequenceNumber = sequenceNumber; }

    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }

    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
}
