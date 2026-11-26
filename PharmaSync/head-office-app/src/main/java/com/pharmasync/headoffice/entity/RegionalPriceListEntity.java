package com.pharmasync.headoffice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "regional_price_lists",
        uniqueConstraints = @UniqueConstraint(name = "uk_region_med", columnNames = {"regionCode", "medicineId"}))
public class RegionalPriceListEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String regionCode;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal tabletPrice;

    @Column(nullable = false)
    private Instant effectiveAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public BigDecimal getTabletPrice() { return tabletPrice; }
    public void setTabletPrice(BigDecimal tabletPrice) { this.tabletPrice = tabletPrice; }

    public Instant getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(Instant effectiveAt) { this.effectiveAt = effectiveAt; }
}
