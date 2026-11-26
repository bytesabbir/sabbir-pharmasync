package com.pharmasync.shared.pack;

import com.pharmasync.shared.enums.UnitLevel;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converts quantities and prices across Box -> Strip -> Tablet pack hierarchy.
 * All stock quantities in batches are stored in base units (Tablets / lowest unit).
 */
public final class UnitConverter {

    private UnitConverter() {
    }

    public static int toBaseTablets(int quantity, UnitLevel unitLevel, int stripsPerBox, int tabletsPerStrip) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative");
        }
        if (stripsPerBox <= 0 || tabletsPerStrip <= 0) {
            throw new IllegalArgumentException("Pack ratios must be positive");
        }
        return switch (unitLevel) {
            case TABLET -> quantity;
            case STRIP -> quantity * tabletsPerStrip;
            case BOX -> quantity * stripsPerBox * tabletsPerStrip;
        };
    }

    public static BigDecimal unitPriceForLevel(BigDecimal baseTabletPrice, UnitLevel unitLevel, int stripsPerBox, int tabletsPerStrip) {
        if (baseTabletPrice == null || baseTabletPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Base tablet price must be non-negative");
        }
        int multiplier = toBaseTablets(1, unitLevel, stripsPerBox, tabletsPerStrip);
        return baseTabletPrice.multiply(BigDecimal.valueOf(multiplier)).setScale(2, RoundingMode.HALF_UP);
    }

    public static String formatBreakdown(int totalTablets, int stripsPerBox, int tabletsPerStrip) {
        int tabletsPerBox = stripsPerBox * tabletsPerStrip;
        int boxes = totalTablets / tabletsPerBox;
        int remAfterBox = totalTablets % tabletsPerBox;
        int strips = remAfterBox / tabletsPerStrip;
        int tablets = remAfterBox % tabletsPerStrip;
        return boxes + " Box, " + strips + " Strip, " + tablets + " Tablet (" + totalTablets + " base units)";
    }
}
