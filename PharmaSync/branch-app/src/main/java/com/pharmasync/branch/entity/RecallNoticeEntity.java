package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recall_notices")
public class RecallNoticeEntity {
    @Id
    @Column(length = 50)
    private String recallId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false)
    private Instant recalledAt;

    @Column(nullable = false)
    private Instant receivedAtBranchAt;

    @Column(nullable = false)
    private String issuedBy;

    public String getRecallId() { return recallId; }
    public void setRecallId(String recallId) { this.recallId = recallId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Instant getRecalledAt() { return recalledAt; }
    public void setRecalledAt(Instant recalledAt) { this.recalledAt = recalledAt; }

    public Instant getReceivedAtBranchAt() { return receivedAtBranchAt; }
    public void setReceivedAtBranchAt(Instant receivedAtBranchAt) { this.receivedAtBranchAt = receivedAtBranchAt; }

    public String getIssuedBy() { return issuedBy; }
    public void setIssuedBy(String issuedBy) { this.issuedBy = issuedBy; }
}
