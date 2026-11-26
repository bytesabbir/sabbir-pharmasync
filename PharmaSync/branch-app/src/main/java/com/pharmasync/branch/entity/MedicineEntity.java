package com.pharmasync.branch.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "medicines", indexes = {
        @Index(name = "idx_med_barcode", columnList = "barcode", unique = true),
        @Index(name = "idx_med_generic", columnList = "genericName")
})
public class MedicineEntity {
    @Id
    @Column(length = 40)
    private String medicineId;

    @Column(nullable = false)
    private String genericName;

    @Column(nullable = false)
    private String brandName;

    @Column(nullable = false)
    private String strength;

    @Column(nullable = false)
    private String dosageForm;

    @Column(nullable = false)
    private boolean prescriptionOnly;

    @Column(nullable = false, unique = true)
    private String barcode;

    @Column(nullable = false)
    private int stripsPerBox = 10;

    @Column(nullable = false)
    private int tabletsPerStrip = 10;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal baseTabletPrice;

    @Column(nullable = false)
    private int supplierLeadTimeDays = 5;

    @Column(nullable = false)
    private int safetyStockUnits = 50;

    private long catalogVersion = 1L;
    private Instant updatedAt = Instant.now();

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getGenericName() { return genericName; }
    public void setGenericName(String genericName) { this.genericName = genericName; }

    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }

    public String getStrength() { return strength; }
    public void setStrength(String strength) { this.strength = strength; }

    public String getDosageForm() { return dosageForm; }
    public void setDosageForm(String dosageForm) { this.dosageForm = dosageForm; }

    public boolean isPrescriptionOnly() { return prescriptionOnly; }
    public void setPrescriptionOnly(boolean prescriptionOnly) { this.prescriptionOnly = prescriptionOnly; }

    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public int getStripsPerBox() { return stripsPerBox; }
    public void setStripsPerBox(int stripsPerBox) { this.stripsPerBox = stripsPerBox; }

    public int getTabletsPerStrip() { return tabletsPerStrip; }
    public void setTabletsPerStrip(int tabletsPerStrip) { this.tabletsPerStrip = tabletsPerStrip; }

    public BigDecimal getBaseTabletPrice() { return baseTabletPrice; }
    public void setBaseTabletPrice(BigDecimal baseTabletPrice) { this.baseTabletPrice = baseTabletPrice; }

    public int getSupplierLeadTimeDays() { return supplierLeadTimeDays; }
    public void setSupplierLeadTimeDays(int supplierLeadTimeDays) { this.supplierLeadTimeDays = supplierLeadTimeDays; }

    public int getSafetyStockUnits() { return safetyStockUnits; }
    public void setSafetyStockUnits(int safetyStockUnits) { this.safetyStockUnits = safetyStockUnits; }

    public long getCatalogVersion() { return catalogVersion; }
    public void setCatalogVersion(long catalogVersion) { this.catalogVersion = catalogVersion; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
