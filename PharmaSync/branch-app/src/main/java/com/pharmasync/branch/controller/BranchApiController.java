package com.pharmasync.branch.controller;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.entity.MedicineEntity;
import com.pharmasync.branch.pattern.adapter.BarcodeScannerAdapter;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.service.OutboxSyncService;
import com.pharmasync.branch.service.PosCheckoutService;
import com.pharmasync.shared.dto.PrescriptionDto;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.enums.UnitLevel;
import com.pharmasync.shared.pack.UnitConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BranchApiController {

    private final BarcodeScannerAdapter barcodeScannerAdapter;
    private final BatchRepository batchRepository;
    private final PosCheckoutService posCheckoutService;
    private final OutboxSyncService outboxSyncService;
    private final String branchId;

    public BranchApiController(
            BarcodeScannerAdapter barcodeScannerAdapter,
            BatchRepository batchRepository,
            PosCheckoutService posCheckoutService,
            OutboxSyncService outboxSyncService,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.barcodeScannerAdapter = barcodeScannerAdapter;
        this.batchRepository = batchRepository;
        this.posCheckoutService = posCheckoutService;
        this.outboxSyncService = outboxSyncService;
        this.branchId = branchId;
    }

    public record BarcodeLookupResponse(
            String medicineId,
            String brandName,
            String genericName,
            String strength,
            boolean prescriptionOnly,
            int stripsPerBox,
            int tabletsPerStrip,
            BigDecimal tabletPrice,
            BigDecimal stripPrice,
            BigDecimal boxPrice,
            int availableSafeUnits
    ) {}

    @GetMapping("/pos/barcode/{code}")
    public ResponseEntity<?> lookupBarcode(@PathVariable String code) {
        return barcodeScannerAdapter.scanBarcode(code)
                .map(med -> {
                    LocalDate today = LocalDate.now();
                    int available = batchRepository
                            .findByBranchIdAndMedicineIdAndStatusAndQuantityUnitsGreaterThanOrderByExpiryDateAsc(
                                    branchId, med.getMedicineId(), BatchStatus.ACTIVE, 0)
                            .stream()
                            .filter(b -> !b.getExpiryDate().isBefore(today))
                            .mapToInt(BatchEntity::getQuantityUnits)
                            .sum();
                    return ResponseEntity.ok(new BarcodeLookupResponse(
                            med.getMedicineId(),
                            med.getBrandName(),
                            med.getGenericName(),
                            med.getStrength(),
                            med.isPrescriptionOnly(),
                            med.getStripsPerBox(),
                            med.getTabletsPerStrip(),
                            med.getBaseTabletPrice(),
                            UnitConverter.unitPriceForLevel(med.getBaseTabletPrice(), UnitLevel.STRIP, med.getStripsPerBox(), med.getTabletsPerStrip()),
                            UnitConverter.unitPriceForLevel(med.getBaseTabletPrice(), UnitLevel.BOX, med.getStripsPerBox(), med.getTabletsPerStrip()),
                            available
                    ));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    public record ApiCartRequest(List<PosCheckoutService.CartLineRequest> items, PrescriptionDto prescription) {}

    @PostMapping("/pos/checkout")
    public ResponseEntity<?> checkout(@RequestBody ApiCartRequest req, Authentication auth) {
        try {
            String cashier = auth != null ? auth.getName() : "pharmacist";
            PosCheckoutService.CheckoutResult result = posCheckoutService.processSale(
                    req.items(), req.prescription(), cashier, LocalDate.now(), Instant.now());
            return ResponseEntity.ok(Map.of(
                    "saleId", result.sale().getSaleId(),
                    "receiptNumber", result.sale().getReceiptNumber(),
                    "totalAmount", result.sale().getTotalAmount(),
                    "printedReceipt", result.printedReceipt()
            ));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/sync/trigger")
    public OutboxSyncService.SyncSummary triggerSync(@RequestParam(defaultValue = "2147483647") int maxBatches) {
        return outboxSyncService.synchronizeNow(maxBatches);
    }

    @PostMapping("/sync/offline")
    public Map<String, Object> toggleOffline(@RequestParam boolean offline) {
        var state = outboxSyncService.setSimulatedOffline(offline);
        return Map.of("branchId", state.getBranchId(), "simulatedOffline", state.isSimulatedOffline());
    }
}
