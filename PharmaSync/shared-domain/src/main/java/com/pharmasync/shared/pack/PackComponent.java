package com.pharmasync.shared.pack;

import com.pharmasync.shared.enums.UnitLevel;
import java.math.BigDecimal;

/**
 * Composite pattern component representing a medicine packaging unit (Box, Strip, or Tablet).
 */
public interface PackComponent {
    UnitLevel getUnitLevel();
    int getTotalTablets();
    BigDecimal getPrice();
    String describe();
}
