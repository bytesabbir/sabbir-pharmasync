package com.pharmasync.branch.pattern.adapter;

import com.pharmasync.branch.entity.MedicineEntity;
import com.pharmasync.branch.repository.MedicineRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class MockBarcodeScannerAdapter implements BarcodeScannerAdapter {

    private final MedicineRepository medicineRepository;

    public MockBarcodeScannerAdapter(MedicineRepository medicineRepository) {
        this.medicineRepository = medicineRepository;
    }

    @Override
    public Optional<MedicineEntity> scanBarcode(String rawBarcode) {
        if (rawBarcode == null || rawBarcode.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawBarcode.trim();
        return medicineRepository.findByBarcode(normalized);
    }
}
