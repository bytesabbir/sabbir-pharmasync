package com.pharmasync.shared.rules;

import com.pharmasync.shared.dto.ReorderSuggestionDto;

/**
 * FR9: Automatic Reordering calculation:
 * Average Daily Sales = Total 30-Day Sales / 30.0
 * Reorder Point = ceil(Average Daily Sales * Supplier Lead Time) + Safety Stock
 * Suggested Order Quantity = max(0, Reorder Point - Current Stock)
 */
public final class ReorderCalculator {

    private ReorderCalculator() {
    }

    public static ReorderSuggestionDto calculate(
            String branchId,
            String medicineId,
            String medicineName,
            int total30DaySalesUnits,
            int supplierLeadTimeDays,
            int safetyStockUnits,
            int currentAvailableUnits) {
        double avgDailySales = total30DaySalesUnits / 30.0;
        int reorderPoint = (int) Math.ceil(avgDailySales * supplierLeadTimeDays) + safetyStockUnits;
        int suggestedOrder = Math.max(0, reorderPoint - currentAvailableUnits);

        return new ReorderSuggestionDto(
                branchId,
                medicineId,
                medicineName,
                total30DaySalesUnits,
                Math.round(avgDailySales * 100.0) / 100.0,
                supplierLeadTimeDays,
                safetyStockUnits,
                reorderPoint,
                currentAvailableUnits,
                suggestedOrder
        );
    }
}
