package com.pharmasync.headoffice.service;

import com.pharmasync.headoffice.entity.*;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.shared.enums.BatchStatus;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Component
public class HeadOfficeDataSeeder implements CommandLineRunner {

    private final BranchRepository branchRepository;
    private final CentralMedicineRepository medicineRepository;
    private final RegionalPriceListRepository priceListRepository;
    private final CentralBatchRepository batchRepository;
    private final CentralStockMovementRepository movementRepository;

    public HeadOfficeDataSeeder(
            BranchRepository branchRepository,
            CentralMedicineRepository medicineRepository,
            RegionalPriceListRepository priceListRepository,
            CentralBatchRepository batchRepository,
            CentralStockMovementRepository movementRepository) {
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.priceListRepository = priceListRepository;
        this.batchRepository = batchRepository;
        this.movementRepository = movementRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (branchRepository.count() > 0) {
            return;
        }

        seedBranch("BR-01", "Dhaka Dhanmondi Branch", "DHAKA", "branch-01-secret");
        seedBranch("BR-02", "Chattogram GEC Branch", "CHATTOGRAM", "branch-02-secret");
        seedBranch("BR-03", "Sylhet Zindabazar Branch", "SYLHET", "branch-03-secret");

        seedMedicine("MED-001", "Paracetamol", "Napa", "500mg", "Tablet", false, "8901001001", 10, 10, new BigDecimal("1.20"), 4, 150);
        seedMedicine("MED-002", "Azithromycin", "Zimax", "500mg", "Tablet", true, "8901001002", 5, 6, new BigDecimal("35.00"), 5, 60);
        seedMedicine("MED-003", "Omeprazole", "Seclo", "20mg", "Capsule", false, "8901001003", 10, 10, new BigDecimal("6.00"), 3, 100);
        seedMedicine("MED-004", "Cefixime", "Cef-3", "200mg", "Capsule", true, "8901001004", 5, 6, new BigDecimal("42.00"), 6, 50);
        seedMedicine("MED-005", "Metformin", "Comet", "500mg", "Tablet", false, "8901001005", 10, 10, new BigDecimal("3.50"), 4, 120);
        seedMedicine("MED-006", "Amoxicillin + Clavulanic Acid", "Moxaclav", "625mg", "Tablet", true, "8901001006", 4, 6, new BigDecimal("32.00"), 5, 48);

        LocalDate today = LocalDate.now();
        for (String br : new String[]{"BR-01", "BR-02", "BR-03"}) {
            seedBatch(br, "B-NAPA-01", "MED-001", today.plusDays(45), 300, new BigDecimal("0.90"), new BigDecimal("1.20"), BatchStatus.ACTIVE);
            seedBatch(br, "B-NAPA-02", "MED-001", today.plusDays(320), 600, new BigDecimal("0.90"), new BigDecimal("1.20"), BatchStatus.ACTIVE);
            seedBatch(br, "B-ZIM-01", "MED-002", today.plusDays(75), 90, new BigDecimal("28.00"), new BigDecimal("35.00"), BatchStatus.ACTIVE);
            seedBatch(br, "B-SEC-01", "MED-003", today.plusDays(210), 400, new BigDecimal("4.50"), new BigDecimal("6.00"), BatchStatus.ACTIVE);
            seedBatch(br, "B-CEF-01", "MED-004", today.plusDays(60), 60, new BigDecimal("34.00"), new BigDecimal("42.00"), BatchStatus.ACTIVE);
        }
    }

    private void seedBranch(String id, String name, String region, String secret) {
        BranchEntity b = new BranchEntity();
        b.setBranchId(id);
        b.setName(name);
        b.setRegionCode(region);
        b.setDeviceSecret(secret);
        branchRepository.save(b);
    }

    private void seedMedicine(String id, String generic, String brand, String strength, String form,
                              boolean rxOnly, String barcode, int stripsPerBox, int tabletsPerStrip,
                              BigDecimal price, int leadTime, int safetyStock) {
        CentralMedicineEntity m = new CentralMedicineEntity();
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

        for (String region : new String[]{"DHAKA", "CHATTOGRAM", "SYLHET"}) {
            RegionalPriceListEntity rp = new RegionalPriceListEntity();
            rp.setRegionCode(region);
            rp.setMedicineId(id);
            rp.setTabletPrice(price);
            rp.setEffectiveAt(Instant.now().minusSeconds(86400));
            priceListRepository.save(rp);
        }
    }

    private void seedBatch(String branchId, String batchNumber, String medicineId, LocalDate expiry, int qty,
                           BigDecimal buy, BigDecimal sell, BatchStatus status) {
        CentralBatchEntity b = new CentralBatchEntity();
        b.setBranchId(branchId);
        b.setBatchNumber(batchNumber);
        b.setMedicineId(medicineId);
        b.setExpiryDate(expiry);
        b.setQuantityUnits(qty);
        b.setPurchasePrice(buy);
        b.setSellingPrice(sell);
        b.setStatus(status);
        batchRepository.save(b);

        CentralStockMovementEntity mv = new CentralStockMovementEntity();
        mv.setBranchId(branchId);
        mv.setMedicineId(medicineId);
        mv.setBatchNumber(batchNumber);
        mv.setMovementType("RECEIPT");
        mv.setSignedDeltaUnits(qty);
        mv.setReferenceId("OPENING-STOCK");
        mv.setOccurredAt(Instant.now());
        movementRepository.save(mv);
    }
}
