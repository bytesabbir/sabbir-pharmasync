package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.entity.SaleReturnEntity;
import com.pharmasync.branch.entity.StockMovementEntity;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.SaleRepository;
import com.pharmasync.branch.repository.SaleReturnRepository;
import com.pharmasync.branch.repository.StockMovementRepository;
import com.pharmasync.shared.dto.ReturnRequestDto;
import com.pharmasync.shared.enums.OperationType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class ReturnService {

    private final SaleRepository saleRepository;
    private final BatchRepository batchRepository;
    private final SaleReturnRepository saleReturnRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OutboxRecorderService outboxRecorderService;
    private final String branchId;

    public ReturnService(
            SaleRepository saleRepository,
            BatchRepository batchRepository,
            SaleReturnRepository saleReturnRepository,
            StockMovementRepository stockMovementRepository,
            OutboxRecorderService outboxRecorderService,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.saleRepository = saleRepository;
        this.batchRepository = batchRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.outboxRecorderService = outboxRecorderService;
        this.branchId = branchId;
    }

    @Transactional
    public SaleReturnEntity processReturn(String receiptNumber, String medicineId, String batchNumber, int returnedBaseUnits, String reason) {
        if (returnedBaseUnits <= 0) {
            throw new IllegalArgumentException("Returned quantity must be positive.");
        }
        saleRepository.findByReceiptNumber(receiptNumber)
                .orElseThrow(() -> new IllegalArgumentException("Receipt not found: " + receiptNumber));

        BatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseThrow(() -> new IllegalArgumentException("Batch not found: " + batchNumber));

        batch.setQuantityUnits(batch.getQuantityUnits() + returnedBaseUnits);
        batchRepository.save(batch);

        Instant now = Instant.now();
        BigDecimal refund = batch.getSellingPrice().multiply(BigDecimal.valueOf(returnedBaseUnits));

        SaleReturnEntity ret = new SaleReturnEntity();
        ret.setReturnId(UUID.randomUUID());
        ret.setBranchId(branchId);
        ret.setReceiptNumber(receiptNumber);
        ret.setMedicineId(medicineId);
        ret.setBatchNumber(batchNumber);
        ret.setReturnedBaseUnits(returnedBaseUnits);
        ret.setRefundAmount(refund);
        ret.setReason(reason != null && !reason.isBlank() ? reason : "Customer return");
        ret.setReturnedAt(now);
        SaleReturnEntity saved = saleReturnRepository.save(ret);

        StockMovementEntity movement = new StockMovementEntity();
        movement.setBranchId(branchId);
        movement.setMedicineId(medicineId);
        movement.setBatchNumber(batchNumber);
        movement.setMovementType("RETURN");
        movement.setSignedDeltaUnits(returnedBaseUnits);
        movement.setReferenceId(receiptNumber);
        movement.setOccurredAt(now);
        stockMovementRepository.save(movement);

        ReturnRequestDto payload = new ReturnRequestDto(
                saved.getReturnId(), branchId, receiptNumber, medicineId, batchNumber,
                returnedBaseUnits, refund, saved.getReason(), now);
        outboxRecorderService.recordOperation(OperationType.SALE_RETURNED, payload, now);

        return saved;
    }
}
