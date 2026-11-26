package com.pharmasync.shared.pack;

import com.pharmasync.shared.enums.UnitLevel;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Composite node representing a Strip containing multiple TabletUnit items.
 */
public class StripPack implements PackComponent {
    private final String medicineCode;
    private final List<PackComponent> children = new ArrayList<>();

    public StripPack(String medicineCode, int tabletsPerStrip, BigDecimal pricePerTablet) {
        this.medicineCode = medicineCode;
        for (int i = 0; i < tabletsPerStrip; i++) {
            children.add(new TabletUnit(medicineCode, pricePerTablet));
        }
    }

    public List<PackComponent> getChildren() {
        return Collections.unmodifiableList(children);
    }

    @Override
    public UnitLevel getUnitLevel() {
        return UnitLevel.STRIP;
    }

    @Override
    public int getTotalTablets() {
        return children.stream().mapToInt(PackComponent::getTotalTablets).sum();
    }

    @Override
    public BigDecimal getPrice() {
        return children.stream()
                .map(PackComponent::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public String describe() {
        return medicineCode + " [1 Strip = " + getTotalTablets() + " Tablets]";
    }
}
