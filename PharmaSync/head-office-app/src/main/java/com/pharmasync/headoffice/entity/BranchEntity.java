package com.pharmasync.headoffice.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "branches")
public class BranchEntity {
    @Id
    @Column(length = 30)
    private String branchId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 40)
    private String regionCode;

    @Column(nullable = false)
    private String deviceSecret;

    private Instant lastSyncAt;
    private long lastAckSequence = 0L;
    private long pendingOperationsReported = 0L;

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }

    public String getDeviceSecret() { return deviceSecret; }
    public void setDeviceSecret(String deviceSecret) { this.deviceSecret = deviceSecret; }

    public Instant getLastSyncAt() { return lastSyncAt; }
    public void setLastSyncAt(Instant lastSyncAt) { this.lastSyncAt = lastSyncAt; }

    public long getLastAckSequence() { return lastAckSequence; }
    public void setLastAckSequence(long lastAckSequence) { this.lastAckSequence = lastAckSequence; }

    public long getPendingOperationsReported() { return pendingOperationsReported; }
    public void setPendingOperationsReported(long pendingOperationsReported) { this.pendingOperationsReported = pendingOperationsReported; }
}
