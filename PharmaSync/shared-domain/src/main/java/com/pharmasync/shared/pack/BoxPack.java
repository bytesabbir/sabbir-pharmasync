package com.pharmasync.shared.pack;

import com.pharmasync.shared.enums.UnitLevel;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Composite node representing a Box containing multiple StripPack items.
 */
public class BoxPack implements PackComponent {
    private final String medicineCode;
    private final List<PackComponent> strips = new ArrayList<>();

    public BoxPack(String medicineCode, int stripsPerBox, int tabletsPerStrip, BigDecimal pricePerTablet) {
        this.medicineCode = medicineCode;
        for (int i = 0; i < stripsPerBox; i++) {
            strips.add(new StripPack(medicineCode, tabletsPerStrip, pricePerTablet));
        }
    }

    public List<PackComponent> getStrips() {
        return Collections.unmodifiableList(strips);
    }

    @Override
    public UnitLevel getUnitLevel() {
        return UnitLevel.BOX;
    }

    @Override
    public int getTotalTablets() {
        return strips.stream().mapToInt(PackComponent::getTotalTablets).sum();
    }

    @Override
    public BigDecimal getPrice() {
        return strips.stream()
                .map(PackComponent::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public String describe() {
        return medicineCode + " [1 Box = " + strips.size() + " Strips = " + getTotalTablets() + " Tablets]";
    }
}
