package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "branch_sync_state")
public class BranchSyncStateEntity {
    @Id
    @Column(length = 30)
    private String branchId;

    private long nextSequenceNumber = 1L;
    private long lastAckSequenceNumber = 0L;
    private boolean simulatedOffline = false;
    private Instant lastSuccessfulSyncAt;
    private String lastSyncError;

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public long getNextSequenceNumber() { return nextSequenceNumber; }
    public void setNextSequenceNumber(long nextSequenceNumber) { this.nextSequenceNumber = nextSequenceNumber; }

    public long getLastAckSequenceNumber() { return lastAckSequenceNumber; }
    public void setLastAckSequenceNumber(long lastAckSequenceNumber) { this.lastAckSequenceNumber = lastAckSequenceNumber; }

    public boolean isSimulatedOffline() { return simulatedOffline; }
    public void setSimulatedOffline(boolean simulatedOffline) { this.simulatedOffline = simulatedOffline; }

    public Instant getLastSuccessfulSyncAt() { return lastSuccessfulSyncAt; }
    public void setLastSuccessfulSyncAt(Instant lastSuccessfulSyncAt) { this.lastSuccessfulSyncAt = lastSuccessfulSyncAt; }

    public String getLastSyncError() { return lastSyncError; }
    public void setLastSyncError(String lastSyncError) { this.lastSyncError = lastSyncError; }
}
