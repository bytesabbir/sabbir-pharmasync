package com.pharmasync.branch.controller;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.repository.*;
import com.pharmasync.branch.service.*;
import com.pharmasync.shared.dto.PrescriptionDto;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.enums.SyncStatus;
import com.pharmasync.shared.enums.UnitLevel;
import org.springframework.beans.factory.annotation.Value;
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
public class BranchWebController {

    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final SaleRepository saleRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final SaleReturnRepository saleReturnRepository;
    private final StockCountRepository stockCountRepository;
    private final StockTransferRepository transferRepository;
    private final RecallNoticeRepository recallNoticeRepository;
    private final OutboxEventRepository outboxRepository;
    private final PosCheckoutService posCheckoutService;
    private final ReturnService returnService;
    private final StockManagementService stockManagementService;
    private final BranchTransferService transferService;
    private final OutboxSyncService outboxSyncService;
    private final String branchId;
    private final String branchName;

    public BranchWebController(
            MedicineRepository medicineRepository,
            BatchRepository batchRepository,
            SaleRepository saleRepository,
            PrescriptionRepository prescriptionRepository,
            SaleReturnRepository saleReturnRepository,
            StockCountRepository stockCountRepository,
            StockTransferRepository transferRepository,
            RecallNoticeRepository recallNoticeRepository,
            OutboxEventRepository outboxRepository,
            PosCheckoutService posCheckoutService,
            ReturnService returnService,
            StockManagementService stockManagementService,
            BranchTransferService transferService,
            OutboxSyncService outboxSyncService,
            @Value("${pharmasync.branch.id}") String branchId,
            @Value("${pharmasync.branch.name}") String branchName) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.stockCountRepository = stockCountRepository;
        this.transferRepository = transferRepository;
        this.recallNoticeRepository = recallNoticeRepository;
        this.outboxRepository = outboxRepository;
        this.posCheckoutService = posCheckoutService;
        this.returnService = returnService;
        this.stockManagementService = stockManagementService;
        this.transferService = transferService;
        this.outboxSyncService = outboxSyncService;
        this.branchId = branchId;
        this.branchName = branchName;
    }

    @ModelAttribute
    public void commonAttributes(Model model) {
        model.addAttribute("branchId", branchId);
        model.addAttribute("branchName", branchName);
        var syncState = outboxSyncService.getSyncState();
        model.addAttribute("isOffline", syncState.isSimulatedOffline());
        model.addAttribute("pendingCount", outboxRepository.countBySyncStatus(SyncStatus.PENDING) + outboxRepository.countBySyncStatus(SyncStatus.FAILED));
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        List<BatchEntity> batches = batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId);
        int totalUnits = batches.stream().filter(b -> b.getStatus() == BatchStatus.ACTIVE).mapToInt(BatchEntity::getQuantityUnits).sum();
        model.addAttribute("medicineCount", medicineRepository.count());
        model.addAttribute("totalUnits", totalUnits);
        model.addAttribute("salesCount", saleRepository.count());
        model.addAttribute("expiringSoonCount", stockManagementService.findBatchesExpiringWithin90Days(today).size());
        model.addAttribute("recallCount", recallNoticeRepository.count());
        model.addAttribute("recentSales", saleRepository.findAllByOrderBySoldAtDesc().stream().limit(8).toList());
        model.addAttribute("syncState", outboxSyncService.getSyncState());
        return "dashboard";
    }

    @GetMapping("/pos")
    public String pos(Model model, @RequestParam(required = false) String query) {
        var medicines = (query != null && !query.isBlank())
                ? medicineRepository.findByGenericNameContainingIgnoreCaseOrBrandNameContainingIgnoreCase(query, query)
                : medicineRepository.findAll();
        model.addAttribute("medicines", medicines);
        model.addAttribute("query", query);
        model.addAttribute("recentSales", saleRepository.findAllByOrderBySoldAtDesc().stream().limit(5).toList());
        return "pos";
    }

    @PostMapping("/pos/checkout-form")
    public String checkoutForm(
            @RequestParam String medicineId,
            @RequestParam UnitLevel unitLevel,
            @RequestParam int quantity,
            @RequestParam(required = false) String prescriberRegNo,
            @RequestParam(required = false) String patientName,
            @RequestParam(required = false) String prescriptionDate,
            Authentication auth,
            RedirectAttributes ra) {
        try {
            PrescriptionDto rx = null;
            if (prescriberRegNo != null && !prescriberRegNo.isBlank()) {
                LocalDate rxDate = (prescriptionDate != null && !prescriptionDate.isBlank())
                        ? LocalDate.parse(prescriptionDate) : LocalDate.now();
                rx = new PrescriptionDto(prescriberRegNo, patientName, rxDate);
            }
            var result = posCheckoutService.processSale(
                    List.of(new PosCheckoutService.CartLineRequest(medicineId, unitLevel, quantity)),
                    rx,
                    auth != null ? auth.getName() : "pharmacist",
                    LocalDate.now(),
                    Instant.now()
            );
            ra.addFlashAttribute("successMessage", "Sale completed! Receipt: " + result.sale().getReceiptNumber() + " | Total: BDT " + result.sale().getTotalAmount());
            ra.addFlashAttribute("receiptText", result.printedReceipt());
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos";
    }

    @GetMapping("/catalogue")
    public String catalogue(Model model) {
        model.addAttribute("medicines", medicineRepository.findAll());
        return "catalogue";
    }

    @GetMapping("/inventory")
    public String inventory(Model model) {
        model.addAttribute("batches", batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId));
        return "inventory";
    }

    @GetMapping("/receiving")
    public String receiving(Model model) {
        model.addAttribute("medicines", medicineRepository.findAll());
        model.addAttribute("batches", batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId));
        return "receiving";
    }

    @PostMapping("/receiving")
    public String receiveStock(
            @RequestParam String medicineId,
            @RequestParam String batchNumber,
            @RequestParam String expiryDate,
            @RequestParam int quantityUnits,
            @RequestParam BigDecimal purchasePrice,
            @RequestParam BigDecimal sellingPrice,
            RedirectAttributes ra) {
        try {
            stockManagementService.receiveStock(medicineId, batchNumber, LocalDate.parse(expiryDate), quantityUnits, purchasePrice, sellingPrice);
            ra.addFlashAttribute("successMessage", "Stock received for batch " + batchNumber);
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/receiving";
    }

    @GetMapping("/counting")
    public String counting(Model model) {
        model.addAttribute("batches", batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId));
        model.addAttribute("counts", stockCountRepository.findAllByOrderByCountedAtDesc());
        return "counting";
    }

    @PostMapping("/counting")
    public String recordCount(
            @RequestParam String batchNumber,
            @RequestParam int physicalQuantityUnits,
            @RequestParam String reason,
            Authentication auth,
            RedirectAttributes ra) {
        try {
            stockManagementService.recordStockCount(batchNumber, physicalQuantityUnits, reason, auth != null ? auth.getName() : "pharmacist");
            ra.addFlashAttribute("successMessage", "Stock count recorded for batch " + batchNumber);
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/counting";
    }

    @GetMapping("/returns")
    public String returns(Model model) {
        model.addAttribute("sales", saleRepository.findAllByOrderBySoldAtDesc());
        model.addAttribute("returns", saleReturnRepository.findAllByOrderByReturnedAtDesc());
        return "returns";
    }

    @PostMapping("/returns")
    public String processReturn(
            @RequestParam String receiptNumber,
            @RequestParam String medicineId,
            @RequestParam String batchNumber,
            @RequestParam int returnedBaseUnits,
            @RequestParam String reason,
            RedirectAttributes ra) {
        try {
            returnService.processReturn(receiptNumber, medicineId, batchNumber, returnedBaseUnits, reason);
            ra.addFlashAttribute("successMessage", "Return processed for receipt " + receiptNumber);
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/returns";
    }

    @GetMapping("/transfers")
    public String transfers(Model model) {
        model.addAttribute("batches", batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId));
        model.addAttribute("transfers", transferRepository.findAllByOrderByDispatchedAtDesc());
        return "transfers";
    }

    @PostMapping("/transfers/dispatch")
    public String dispatchTransfer(
            @RequestParam String destinationBranchId,
            @RequestParam String batchNumber,
            @RequestParam int quantityUnits,
            RedirectAttributes ra) {
        try {
            transferService.dispatchTransfer(destinationBranchId, batchNumber, quantityUnits);
            ra.addFlashAttribute("successMessage", "Transfer dispatched to " + destinationBranchId);
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/transfers";
    }

    @PostMapping("/transfers/{id}/receive")
    public String receiveTransfer(@PathVariable UUID id, @RequestParam int receivedQuantityUnits, RedirectAttributes ra) {
        try {
            transferService.confirmReceipt(id, receivedQuantityUnits);
            ra.addFlashAttribute("successMessage", "Transfer receipt confirmed.");
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/transfers";
    }

    @GetMapping("/prescriptions")
    public String prescriptions(Model model) {
        model.addAttribute("prescriptions", prescriptionRepository.findAllByOrderByPrescriptionDateDesc());
        return "prescriptions";
    }

    @GetMapping("/recalls")
    public String recalls(Model model) {
        model.addAttribute("recalls", recallNoticeRepository.findAllByOrderByRecalledAtDesc());
        return "recalls";
    }

    @GetMapping("/sync")
    public String syncStatus(Model model) {
        model.addAttribute("syncState", outboxSyncService.getSyncState());
        model.addAttribute("outboxEvents", outboxRepository.findAllByOrderBySequenceNumberDesc().stream().limit(50).toList());
        model.addAttribute("ackedCount", outboxRepository.countBySyncStatus(SyncStatus.ACKNOWLEDGED));
        return "sync";
    }

    @PostMapping("/sync/run")
    public String runSync(RedirectAttributes ra) {
        var summary = outboxSyncService.synchronizeNow(Integer.MAX_VALUE);
        ra.addFlashAttribute("successMessage", summary.message());
        return "redirect:/sync";
    }

    @PostMapping("/sync/toggle-offline")
    public String toggleOffline(@RequestParam boolean offline, RedirectAttributes ra) {
        outboxSyncService.setSimulatedOffline(offline);
        ra.addFlashAttribute("successMessage", offline ? "Branch switched to OFFLINE mode." : "Branch switched to ONLINE mode.");
        return "redirect:/sync";
    }

    @GetMapping("/expiry")
    public String expiryReport(Model model) {
        model.addAttribute("expiringBatches", stockManagementService.findBatchesExpiringWithin90Days(LocalDate.now()));
        return "expiry";
    }

    @GetMapping("/reorder")
    public String reorderSuggestions(Model model) {
        model.addAttribute("suggestions", stockManagementService.generateReorderSuggestions());
        return "reorder";
    }
}
