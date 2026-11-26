package com.pharmasync.headoffice.entity;

import com.pharmasync.shared.enums.ConflictType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conflict_records")
public class ConflictRecordEntity {
    @Id
    private UUID conflictId;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ConflictType conflictType;

    @Column(length = 40)
    private String medicineId;

    @Column(length = 60)
    private String batchNumber;

    @Column(length = 80)
    private String referenceReceipt;

    private int affectedUnits;

    @Column(precision = 12, scale = 2)
    private BigDecimal financialDifference = BigDecimal.ZERO;

    @Column(nullable = false, length = 500)
    private String description;

    private boolean resolved = false;

    @Column(nullable = false)
    private Instant detectedAt;

    public UUID getConflictId() { return conflictId; }
    public void setConflictId(UUID conflictId) { this.conflictId = conflictId; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public ConflictType getConflictType() { return conflictType; }
    public void setConflictType(ConflictType conflictType) { this.conflictType = conflictType; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public String getReferenceReceipt() { return referenceReceipt; }
    public void setReferenceReceipt(String referenceReceipt) { this.referenceReceipt = referenceReceipt; }

    public int getAffectedUnits() { return affectedUnits; }
    public void setAffectedUnits(int affectedUnits) { this.affectedUnits = affectedUnits; }

    public BigDecimal getFinancialDifference() { return financialDifference; }
    public void setFinancialDifference(BigDecimal financialDifference) { this.financialDifference = financialDifference; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isResolved() { return resolved; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }

    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
}
