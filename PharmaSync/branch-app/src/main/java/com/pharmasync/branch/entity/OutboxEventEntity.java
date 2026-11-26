package com.pharmasync.branch.entity;

import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.SyncStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events", indexes = {
        @Index(name = "idx_outbox_status_seq", columnList = "syncStatus, sequenceNumber"),
        @Index(name = "idx_outbox_op_id", columnList = "operationId", unique = true)
})
public class OutboxEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID operationId;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private OperationType operationType;

    @Lob
    @Column(nullable = false, columnDefinition = "CLOB")
    private String payloadJson;

    @Column(nullable = false)
    private long sequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SyncStatus syncStatus = SyncStatus.PENDING;

    @Column(nullable = false)
    private int retryCount = 0;

    private Instant nextRetryAt;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant acknowledgedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public OperationType getOperationType() { return operationType; }
    public void setOperationType(OperationType operationType) { this.operationType = operationType; }

    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }

    public long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(long sequenceNumber) { this.sequenceNumber = sequenceNumber; }

    public SyncStatus getSyncStatus() { return syncStatus; }
    public void setSyncStatus(SyncStatus syncStatus) { this.syncStatus = syncStatus; }

    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }

    public Instant getNextRetryAt() { return nextRetryAt; }
    public void setNextRetryAt(Instant nextRetryAt) { this.nextRetryAt = nextRetryAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
}
