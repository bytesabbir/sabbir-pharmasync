package com.pharmasync.shared.dto;

public record ReorderSuggestionDto(
        String branchId,
        String medicineId,
        String medicineName,
        int total30DaySalesUnits,
        double averageDailySales,
        int supplierLeadTimeDays,
        int safetyStockUnits,
        int reorderPointUnits,
        int currentAvailableUnits,
        int suggestedOrderUnits
) {}
