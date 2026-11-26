package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sale_returns")
public class SaleReturnEntity {
    @Id
    private UUID returnId;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 60)
    private String receiptNumber;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Column(nullable = false)
    private int returnedBaseUnits;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal refundAmount;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false)
    private Instant returnedAt;

    public UUID getReturnId() { return returnId; }
    public void setReturnId(UUID returnId) { this.returnId = returnId; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getReceiptNumber() { return receiptNumber; }
    public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public int getReturnedBaseUnits() { return returnedBaseUnits; }
    public void setReturnedBaseUnits(int returnedBaseUnits) { this.returnedBaseUnits = returnedBaseUnits; }

    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal refundAmount) { this.refundAmount = refundAmount; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Instant getReturnedAt() { return returnedAt; }
    public void setReturnedAt(Instant returnedAt) { this.returnedAt = returnedAt; }
}
