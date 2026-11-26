package com.pharmasync.shared.dto;

import java.math.BigDecimal;

public record MedicineDto(
        String medicineId,
        String genericName,
        String brandName,
        String strength,
        String dosageForm,
        boolean prescriptionOnly,
        String barcode,
        int stripsPerBox,
        int tabletsPerStrip,
        BigDecimal baseTabletPrice,
        int supplierLeadTimeDays,
        int safetyStockUnits,
        long version
) {}
