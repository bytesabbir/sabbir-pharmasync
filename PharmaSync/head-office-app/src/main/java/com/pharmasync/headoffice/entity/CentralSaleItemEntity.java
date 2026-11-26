package com.pharmasync.headoffice.entity;

import com.pharmasync.shared.enums.UnitLevel;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "central_sale_items")
public class CentralSaleItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private CentralSaleEntity sale;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UnitLevel unitLevel;

    @Column(nullable = false)
    private int requestedQuantity;

    @Column(nullable = false)
    private int baseUnitsDeducted;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CentralSaleEntity getSale() { return sale; }
    public void setSale(CentralSaleEntity sale) { this.sale = sale; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public UnitLevel getUnitLevel() { return unitLevel; }
    public void setUnitLevel(UnitLevel unitLevel) { this.unitLevel = unitLevel; }

    public int getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(int requestedQuantity) { this.requestedQuantity = requestedQuantity; }

    public int getBaseUnitsDeducted() { return baseUnitsDeducted; }
    public void setBaseUnitsDeducted(int baseUnitsDeducted) { this.baseUnitsDeducted = baseUnitsDeducted; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
}
