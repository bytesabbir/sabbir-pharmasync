package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sales", indexes = {
        @Index(name = "idx_sale_receipt", columnList = "receiptNumber", unique = true),
        @Index(name = "idx_sale_sold_at", columnList = "soldAt")
})
public class SaleEntity {
    @Id
    private UUID saleId;

    @Column(nullable = false, unique = true, length = 60)
    private String receiptNumber;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 80)
    private String cashierUsername;

    @Column(nullable = false)
    private Instant soldAt;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<SaleItemEntity> items = new ArrayList<>();

    @OneToOne(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private PrescriptionEntity prescription;

    public UUID getSaleId() { return saleId; }
    public void setSaleId(UUID saleId) { this.saleId = saleId; }

    public String getReceiptNumber() { return receiptNumber; }
    public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getCashierUsername() { return cashierUsername; }
    public void setCashierUsername(String cashierUsername) { this.cashierUsername = cashierUsername; }

    public Instant getSoldAt() { return soldAt; }
    public void setSoldAt(Instant soldAt) { this.soldAt = soldAt; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public List<SaleItemEntity> getItems() { return items; }
    public void setItems(List<SaleItemEntity> items) { this.items = items; }

    public PrescriptionEntity getPrescription() { return prescription; }
    public void setPrescription(PrescriptionEntity prescription) { this.prescription = prescription; }
}
