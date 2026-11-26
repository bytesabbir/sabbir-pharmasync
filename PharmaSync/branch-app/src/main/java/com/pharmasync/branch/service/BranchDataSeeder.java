package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.entity.BranchSyncStateEntity;
import com.pharmasync.branch.entity.MedicineEntity;
import com.pharmasync.branch.entity.StockMovementEntity;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.MedicineRepository;
import com.pharmasync.branch.repository.StockMovementRepository;
import com.pharmasync.shared.enums.BatchStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Seeds realistic pharmaceutical catalogue and FEFO multi-batch inventory for local offline operation.
 */
@Component
public class BranchDataSeeder implements CommandLineRunner {

    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final BranchSyncStateRepository syncStateRepository;
    private final String branchId;

    public BranchDataSeeder(
            MedicineRepository medicineRepository,
            BatchRepository batchRepository,
            StockMovementRepository stockMovementRepository,
            BranchSyncStateRepository syncStateRepository,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.syncStateRepository = syncStateRepository;
        this.branchId = branchId;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!syncStateRepository.existsById(branchId)) {
            BranchSyncStateEntity state = new BranchSyncStateEntity();
            state.setBranchId(branchId);
            syncStateRepository.save(state);
        }

        if (medicineRepository.count() > 0) {
            return;
        }

        seedMedicine("MED-001", "Paracetamol", "Napa", "500mg", "Tablet", false, "8901001001", 10, 10, new BigDecimal("1.20"), 4, 150);
        seedMedicine("MED-002", "Azithromycin", "Zimax", "500mg", "Tablet", true, "8901001002", 5, 6, new BigDecimal("35.00"), 5, 60);
        seedMedicine("MED-003", "Omeprazole", "Seclo", "20mg", "Capsule", false, "8901001003", 10, 10, new BigDecimal("6.00"), 3, 100);
        seedMedicine("MED-004", "Cefixime", "Cef-3", "200mg", "Capsule", true, "8901001004", 5, 6, new BigDecimal("42.00"), 6, 50);
        seedMedicine("MED-005", "Metformin", "Comet", "500mg", "Tablet", false, "8901001005", 10, 10, new BigDecimal("3.50"), 4, 120);
        seedMedicine("MED-006", "Amoxicillin + Clavulanic Acid", "Moxaclav", "625mg", "Tablet", true, "8901001006", 4, 6, new BigDecimal("32.00"), 5, 48);

        LocalDate today = LocalDate.now();
        // Multiple batches per medicine (including <90 days near-expiry & 1 expired batch for QA4 demonstration)
        seedBatch("B-NAPA-01", "MED-001", today.plusDays(45), 300, new BigDecimal("0.90"), new BigDecimal("1.20"), BatchStatus.ACTIVE);
        seedBatch("B-NAPA-02", "MED-001", today.plusDays(320), 600, new BigDecimal("0.90"), new BigDecimal("1.20"), BatchStatus.ACTIVE);
        seedBatch("B-NAPA-EXP", "MED-001", today.minusDays(10), 100, new BigDecimal("0.90"), new BigDecimal("1.20"), BatchStatus.EXPIRED);

        seedBatch("B-ZIM-01", "MED-002", today.plusDays(75), 90, new BigDecimal("28.00"), new BigDecimal("35.00"), BatchStatus.ACTIVE);
        seedBatch("B-ZIM-02", "MED-002", today.plusDays(280), 180, new BigDecimal("28.00"), new BigDecimal("35.00"), BatchStatus.ACTIVE);

        seedBatch("B-SEC-01", "MED-003", today.plusDays(210), 400, new BigDecimal("4.50"), new BigDecimal("6.00"), BatchStatus.ACTIVE);
        seedBatch("B-CEF-01", "MED-004", today.plusDays(60), 60, new BigDecimal("34.00"), new BigDecimal("42.00"), BatchStatus.ACTIVE);
        seedBatch("B-COM-01", "MED-005", today.plusDays(190), 500, new BigDecimal("2.50"), new BigDecimal("3.50"), BatchStatus.ACTIVE);
        seedBatch("B-MOX-01", "MED-006", today.plusDays(150), 120, new BigDecimal("25.00"), new BigDecimal("32.00"), BatchStatus.ACTIVE);
    }

    private void seedMedicine(String id, String generic, String brand, String strength, String form,
                              boolean rxOnly, String barcode, int stripsPerBox, int tabletsPerStrip,
                              BigDecimal price, int leadTime, int safetyStock) {
        MedicineEntity m = new MedicineEntity();
        m.setMedicineId(id);
        m.setGenericName(generic);
        m.setBrandName(brand);
        m.setStrength(strength);
        m.setDosageForm(form);
        m.setPrescriptionOnly(rxOnly);
        m.setBarcode(barcode);
        m.setStripsPerBox(stripsPerBox);
        m.setTabletsPerStrip(tabletsPerStrip);
        m.setBaseTabletPrice(price);
        m.setSupplierLeadTimeDays(leadTime);
        m.setSafetyStockUnits(safetyStock);
        medicineRepository.save(m);
    }

    private void seedBatch(String batchNumber, String medicineId, LocalDate expiry, int qty,
                           BigDecimal buy, BigDecimal sell, BatchStatus status) {
        BatchEntity b = new BatchEntity();
        b.setBranchId(branchId);
        b.setBatchNumber(batchNumber);
        b.setMedicineId(medicineId);
        b.setExpiryDate(expiry);
        b.setQuantityUnits(qty);
        b.setPurchasePrice(buy);
        b.setSellingPrice(sell);
        b.setStatus(status);
        batchRepository.save(b);

        StockMovementEntity mv = new StockMovementEntity();
        mv.setBranchId(branchId);
        mv.setMedicineId(medicineId);
        mv.setBatchNumber(batchNumber);
        mv.setMovementType("RECEIPT");
        mv.setSignedDeltaUnits(qty);
        mv.setReferenceId("OPENING-STOCK");
        mv.setOccurredAt(Instant.now());
        stockMovementRepository.save(mv);
    }
}
