package com.pharmasync.shared;

import com.pharmasync.shared.dto.PrescriptionDto;
import com.pharmasync.shared.dto.ReorderSuggestionDto;
import com.pharmasync.shared.enums.UnitLevel;
import com.pharmasync.shared.pack.BoxPack;
import com.pharmasync.shared.pack.UnitConverter;
import com.pharmasync.shared.rules.InventoryReconciliationFormula;
import com.pharmasync.shared.rules.PrescriptionValidator;
import com.pharmasync.shared.rules.ReorderCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SharedDomainTest {

    @Test
    void boxPackHierarchyCalculatesTabletsAndPrice() {
        BoxPack box = new BoxPack("MED-001", 10, 10, new BigDecimal("2.50"));
        assertEquals(100, box.getTotalTablets());
        assertEquals(new BigDecimal("250.00"), box.getPrice());
        assertEquals(100, UnitConverter.toBaseTablets(1, UnitLevel.BOX, 10, 10));
        assertEquals(20, UnitConverter.toBaseTablets(2, UnitLevel.STRIP, 10, 10));
        assertEquals(5, UnitConverter.toBaseTablets(5, UnitLevel.TABLET, 10, 10));
    }

    @Test
    void prescriptionValidatorBlocksMissingPrescriptionDetails() {
        assertThrows(IllegalArgumentException.class,
                () -> PrescriptionValidator.validateIfRequired(true, null));
        assertThrows(IllegalArgumentException.class,
                () -> PrescriptionValidator.validateIfRequired(true,
                        new PrescriptionDto("", "Rahim Uddin", LocalDate.now())));
        assertDoesNotThrow(() -> PrescriptionValidator.validateIfRequired(true,
                new PrescriptionDto("BMDC-45210", "Rahim Uddin", LocalDate.now())));
        assertDoesNotThrow(() -> PrescriptionValidator.validateIfRequired(false, null));
    }

    @Test
    void reconciliationFormulaMatchesEquation() {
        int expected = InventoryReconciliationFormula.calculateExpectedStock(500, 120, 10, 50, 20, -5);
        assertEquals(415, expected);
        assertTrue(InventoryReconciliationFormula.isReconciled(415, 500, 120, 10, 50, 20, -5));
    }

    @Test
    void reorderCalculatorComputesSuggestedOrder() {
        ReorderSuggestionDto dto = ReorderCalculator.calculate(
                "BR-01", "MED-001", "Napa 500mg", 300, 5, 40, 60);
        // avg = 10/day, reorderPoint = (10*5) + 40 = 90, suggested = 90 - 60 = 30
        assertEquals(10.0, dto.averageDailySales());
        assertEquals(90, dto.reorderPointUnits());
        assertEquals(30, dto.suggestedOrderUnits());
    }
}
