package com.pharmasync.branch.pattern.adapter;

import com.pharmasync.branch.entity.MedicineEntity;
import java.util.Optional;

/**
 * Adapter pattern interface for hardware barcode scanner integration.
 */
public interface BarcodeScannerAdapter {
    Optional<MedicineEntity> scanBarcode(String rawBarcode);
}
