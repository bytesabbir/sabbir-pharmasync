package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "stock_counts")
public class StockCountEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Column(nullable = false)
    private int systemQuantityUnits;

    @Column(nullable = false)
    private int physicalQuantityUnits;

    @Column(nullable = false)
    private int varianceUnits;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false)
    private String countedBy;

    @Column(nullable = false)
    private Instant countedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public int getSystemQuantityUnits() { return systemQuantityUnits; }
    public void setSystemQuantityUnits(int systemQuantityUnits) { this.systemQuantityUnits = systemQuantityUnits; }

    public int getPhysicalQuantityUnits() { return physicalQuantityUnits; }
    public void setPhysicalQuantityUnits(int physicalQuantityUnits) { this.physicalQuantityUnits = physicalQuantityUnits; }

    public int getVarianceUnits() { return varianceUnits; }
    public void setVarianceUnits(int varianceUnits) { this.varianceUnits = varianceUnits; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getCountedBy() { return countedBy; }
    public void setCountedBy(String countedBy) { this.countedBy = countedBy; }

    public Instant getCountedAt() { return countedAt; }
    public void setCountedAt(Instant countedAt) { this.countedAt = countedAt; }
}
