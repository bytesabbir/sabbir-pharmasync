package com.pharmasync.headoffice.controller;

import com.pharmasync.headoffice.entity.*;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.headoffice.service.CentralAnalyticsService;
import com.pharmasync.headoffice.service.RecallManagementService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Controller
public class HeadOfficeWebController {

    private final BranchRepository branchRepository;
    private final CentralMedicineRepository medicineRepository;
    private final RegionalPriceListRepository priceListRepository;
    private final CentralBatchRepository batchRepository;
    private final CentralSaleRepository saleRepository;
    private final CentralTransferRepository transferRepository;
    private final SyncAcknowledgementRepository ackRepository;
    private final ConflictRecordRepository conflictRepository;
    private final StockCountTaskRepository stockCountTaskRepository;
    private final CentralPrescriptionRepository prescriptionRepository;
    private final RecallManagementService recallService;
    private final CentralAnalyticsService analyticsService;

    public HeadOfficeWebController(
            BranchRepository branchRepository,
            CentralMedicineRepository medicineRepository,
            RegionalPriceListRepository priceListRepository,
            CentralBatchRepository batchRepository,
            CentralSaleRepository saleRepository,
            CentralTransferRepository transferRepository,
            SyncAcknowledgementRepository ackRepository,
            ConflictRecordRepository conflictRepository,
            StockCountTaskRepository stockCountTaskRepository,
            CentralPrescriptionRepository prescriptionRepository,
            RecallManagementService recallService,
            CentralAnalyticsService analyticsService) {
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.priceListRepository = priceListRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.transferRepository = transferRepository;
        this.ackRepository = ackRepository;
        this.conflictRepository = conflictRepository;
        this.stockCountTaskRepository = stockCountTaskRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.recallService = recallService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/")
    public String dashboard(
            @RequestParam(required = false) String branchId,
            @RequestParam(required = false) String medicineId,
            @RequestParam(required = false) String batchNumber,
            @RequestParam(required = false) String date,
            Model model) {

        List<CentralBatchEntity> filteredBatches = batchRepository.findAllByOrderByExpiryDateAsc().stream()
                .filter(b -> branchId == null || branchId.isBlank() || b.getBranchId().equals(branchId))
                .filter(b -> medicineId == null || medicineId.isBlank() || b.getMedicineId().equals(medicineId))
                .filter(b -> batchNumber == null || batchNumber.isBlank() || b.getBatchNumber().contains(batchNumber))
                .toList();

        List<CentralSaleEntity> filteredSales = saleRepository.findAllByOrderBySoldAtDesc().stream()
                .filter(s -> branchId == null || branchId.isBlank() || s.getBranchId().equals(branchId))
                .filter(s -> date == null || date.isBlank() || s.getSoldAt().toString().startsWith(date))
                .limit(15)
                .toList();

        model.addAttribute("totalBranches", branchRepository.count());
        model.addAttribute("totalMedicines", medicineRepository.count());
        model.addAttribute("totalStockValue", analyticsService.calculateTotalStockValue());
        model.addAttribute("expiringSoonCount", analyticsService.batchesExpiringWithin90Days().size());
        model.addAttribute("openConflicts", conflictRepository.countByResolvedFalse());
        model.addAttribute("stockByProduct", analyticsService.stockByProduct());
        model.addAttribute("stockByBranch", analyticsService.stockByBranch());
        model.addAttribute("branches", branchRepository.findAll());
        model.addAttribute("medicines", medicineRepository.findAll());
        model.addAttribute("batches", filteredBatches);
        model.addAttribute("recentSales", filteredSales);
        model.addAttribute("filterBranch", branchId);
        model.addAttribute("filterMedicine", medicineId);
        model.addAttribute("filterBatch", batchNumber);
        model.addAttribute("filterDate", date);
        return "dashboard";
    }

    @GetMapping("/branches")
    public String branches(Model model) {
        model.addAttribute("branches", branchRepository.findAll());
        return "branches";
    }

    @PostMapping("/branches")
    public String addBranch(@RequestParam String branchId, @RequestParam String name,
                            @RequestParam String regionCode, @RequestParam String deviceSecret, RedirectAttributes ra) {
        BranchEntity b = new BranchEntity();
        b.setBranchId(branchId.trim());
        b.setName(name.trim());
        b.setRegionCode(regionCode.trim().toUpperCase());
        b.setDeviceSecret(deviceSecret.trim());
        branchRepository.save(b);
        ra.addFlashAttribute("successMessage", "Branch saved: " + branchId);
        return "redirect:/branches";
    }

    @GetMapping("/catalogue")
    public String catalogue(Model model) {
        model.addAttribute("medicines", medicineRepository.findAll());
        return "catalogue";
    }

    @PostMapping("/catalogue")
    public String saveMedicine(@RequestParam String medicineId, @RequestParam String genericName,
                               @RequestParam String brandName, @RequestParam String strength,
                               @RequestParam String dosageForm, @RequestParam(defaultValue = "false") boolean prescriptionOnly,
                               @RequestParam String barcode, @RequestParam int stripsPerBox,
                               @RequestParam int tabletsPerStrip, @RequestParam BigDecimal baseTabletPrice,
                               RedirectAttributes ra) {
        CentralMedicineEntity m = medicineRepository.findById(medicineId).orElseGet(CentralMedicineEntity::new);
        m.setMedicineId(medicineId);
        m.setGenericName(genericName);
        m.setBrandName(brandName);
        m.setStrength(strength);
        m.setDosageForm(dosageForm);
        m.setPrescriptionOnly(prescriptionOnly);
        m.setBarcode(barcode);
        m.setStripsPerBox(stripsPerBox);
        m.setTabletsPerStrip(tabletsPerStrip);
        m.setBaseTabletPrice(baseTabletPrice);
        m.setCatalogVersion(m.getCatalogVersion() + 1);
        m.setUpdatedAt(Instant.now());
        medicineRepository.save(m);
        ra.addFlashAttribute("successMessage", "Medicine updated centrally (v" + m.getCatalogVersion() + ")");
        return "redirect:/catalogue";
    }

    @GetMapping("/pricing")
    public String pricing(Model model) {
        model.addAttribute("prices", priceListRepository.findAll());
        model.addAttribute("medicines", medicineRepository.findAll());
        return "pricing";
    }

    @PostMapping("/pricing")
    public String updatePrice(@RequestParam String regionCode, @RequestParam String medicineId,
                              @RequestParam BigDecimal tabletPrice, RedirectAttributes ra) {
        RegionalPriceListEntity rp = priceListRepository.findByRegionCodeAndMedicineId(regionCode, medicineId)
                .orElseGet(RegionalPriceListEntity::new);
        rp.setRegionCode(regionCode);
        rp.setMedicineId(medicineId);
        rp.setTabletPrice(tabletPrice);
        rp.setEffectiveAt(Instant.now());
        priceListRepository.save(rp);
        ra.addFlashAttribute("successMessage", "Regional price updated for " + medicineId + " in " + regionCode);
        return "redirect:/pricing";
    }

    @GetMapping("/inventory")
    public String inventory(Model model) {
        model.addAttribute("batches", batchRepository.findAllByOrderByExpiryDateAsc());
        return "inventory";
    }

    @GetMapping("/recalls")
    public String recalls(Model model) {
        model.addAttribute("reports", recallService.generateConsolidatedReports());
        model.addAttribute("batches", batchRepository.findAllByOrderByExpiryDateAsc());
        return "recalls";
    }

    @PostMapping("/recalls")
    public String issueRecall(@RequestParam String batchNumber, @RequestParam String medicineId,
                              @RequestParam String reason, Authentication auth, RedirectAttributes ra) {
        recallService.issueBatchRecall(batchNumber, medicineId, reason, auth != null ? auth.getName() : "admin");
        ra.addFlashAttribute("successMessage", "Central recall issued for batch " + batchNumber + ". Branches will block on next sync.");
        return "redirect:/recalls";
    }

    @GetMapping("/transfers")
    public String transfers(Model model) {
        model.addAttribute("transfers", transferRepository.findAllByOrderByDispatchedAtDesc());
        return "transfers";
    }

    @GetMapping("/sync-monitor")
    public String syncMonitor(Model model) {
        model.addAttribute("branches", branchRepository.findAll());
        model.addAttribute("acks", ackRepository.findAllByOrderByAcknowledgedAtDesc().stream().limit(50).toList());
        return "sync-monitor";
    }

    @GetMapping("/conflicts")
    public String conflicts(Model model) {
        model.addAttribute("conflicts", conflictRepository.findAllByOrderByDetectedAtDesc());
        model.addAttribute("tasks", stockCountTaskRepository.findAllByOrderByCreatedAtDesc());
        return "conflicts";
    }

    @PostMapping("/conflicts/{id}/resolve")
    public String resolveConflict(@PathVariable UUID id, RedirectAttributes ra) {
        conflictRepository.findById(id).ifPresent(c -> {
            c.setResolved(true);
            conflictRepository.save(c);
        });
        ra.addFlashAttribute("successMessage", "Conflict marked resolved.");
        return "redirect:/conflicts";
    }

    @GetMapping("/prescriptions")
    public String prescriptions(Model model) {
        model.addAttribute("prescriptions", prescriptionRepository.findAllByOrderByPrescriptionDateDesc());
        return "prescriptions";
    }

    @GetMapping("/expiry")
    public String expiry(Model model) {
        model.addAttribute("expiringBatches", analyticsService.batchesExpiringWithin90Days());
        return "expiry";
    }

    @GetMapping("/reorder")
    public String reorder(Model model) {
        model.addAttribute("suggestions", analyticsService.generateChainReorderSuggestions());
        return "reorder";
    }
}
