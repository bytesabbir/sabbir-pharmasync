package com.pharmasync.headoffice.entity;

import com.pharmasync.shared.enums.BatchStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "central_batches",
        uniqueConstraints = @UniqueConstraint(name = "uk_ho_branch_batch", columnNames = {"branchId", "batchNumber"}),
        indexes = {
                @Index(name = "idx_ho_batch_branch_med", columnList = "branchId, medicineId"),
                @Index(name = "idx_ho_batch_exp", columnList = "expiryDate")
        })
public class CentralBatchEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false)
    private LocalDate expiryDate;

    @Column(nullable = false)
    private int quantityUnits;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal purchasePrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BatchStatus status = BatchStatus.ACTIVE;

    @Column(nullable = false)
    private boolean discrepancyFlagged = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public int getQuantityUnits() { return quantityUnits; }
    public void setQuantityUnits(int quantityUnits) { this.quantityUnits = quantityUnits; }

    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }

    public BigDecimal getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }

    public BatchStatus getStatus() { return status; }
    public void setStatus(BatchStatus status) { this.status = status; }

    public boolean isDiscrepancyFlagged() { return discrepancyFlagged; }
    public void setDiscrepancyFlagged(boolean discrepancyFlagged) { this.discrepancyFlagged = discrepancyFlagged; }
}
