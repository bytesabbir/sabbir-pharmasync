package com.pharmasync.shared.pack;

import com.pharmasync.shared.enums.UnitLevel;
import java.math.BigDecimal;

/**
 * Leaf node in the Composite pack hierarchy representing a single Tablet (base unit).
 */
public class TabletUnit implements PackComponent {
    private final String medicineCode;
    private final BigDecimal pricePerTablet;

    public TabletUnit(String medicineCode, BigDecimal pricePerTablet) {
        this.medicineCode = medicineCode;
        this.pricePerTablet = pricePerTablet;
    }

    @Override
    public UnitLevel getUnitLevel() {
        return UnitLevel.TABLET;
    }

    @Override
    public int getTotalTablets() {
        return 1;
    }

    @Override
    public BigDecimal getPrice() {
        return pricePerTablet;
    }

    @Override
    public String describe() {
        return medicineCode + " [1 Tablet]";
    }
}
