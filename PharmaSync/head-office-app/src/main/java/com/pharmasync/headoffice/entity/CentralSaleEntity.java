package com.pharmasync.headoffice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "central_sales")
public class CentralSaleEntity {
    @Id
    private UUID saleId;

    @Column(nullable = false, unique = true, length = 60)
    private String receiptNumber;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false)
    private String cashierUsername;

    @Column(nullable = false)
    private Instant soldAt;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<CentralSaleItemEntity> items = new ArrayList<>();

    @OneToOne(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private CentralPrescriptionEntity prescription;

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

    public List<CentralSaleItemEntity> getItems() { return items; }
    public void setItems(List<CentralSaleItemEntity> items) { this.items = items; }

    public CentralPrescriptionEntity getPrescription() { return prescription; }
    public void setPrescription(CentralPrescriptionEntity prescription) { this.prescription = prescription; }
}
