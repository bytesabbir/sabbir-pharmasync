package com.pharmasync.headoffice.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_count_tasks")
public class StockCountTaskEntity {
    @Id
    private UUID taskId;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    private int negativeStockUnits;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(nullable = false)
    private Instant createdAt;

    public UUID getTaskId() { return taskId; }
    public void setTaskId(UUID taskId) { this.taskId = taskId; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public int getNegativeStockUnits() { return negativeStockUnits; }
    public void setNegativeStockUnits(int negativeStockUnits) { this.negativeStockUnits = negativeStockUnits; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
