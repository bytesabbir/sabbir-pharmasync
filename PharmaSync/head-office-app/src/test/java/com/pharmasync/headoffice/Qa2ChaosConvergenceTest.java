package com.pharmasync.headoffice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmasync.headoffice.entity.CentralBatchEntity;
import com.pharmasync.headoffice.repository.CentralBatchRepository;
import com.pharmasync.headoffice.service.CentralAnalyticsService;
import com.pharmasync.headoffice.service.CentralSyncService;
import com.pharmasync.shared.command.OperationEnvelope;
import com.pharmasync.shared.dto.*;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.TransferStatus;
import com.pharmasync.shared.enums.UnitLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * QA2: Multi-branch chaos convergence test across BR-01, BR-02, BR-03.
 */
@SpringBootTest
@ActiveProfiles("test")
class Qa2ChaosConvergenceTest {

    @Autowired
    private CentralSyncService syncService;
    @Autowired
    private CentralBatchRepository batchRepository;
    @Autowired
    private CentralAnalyticsService analyticsService;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void threeBranchConcurrentOperationsConvergeAndReconcile() throws Exception {
        int startBr1 = batchRepository.findByBranchIdAndBatchNumber("BR-01", "B-NAPA-02").orElseThrow().getQuantityUnits();
        int startBr2 = batchRepository.findByBranchIdAndBatchNumber("BR-02", "B-NAPA-02").orElseThrow().getQuantityUnits();
        int startBr3 = batchRepository.findByBranchIdAndBatchNumber("BR-03", "B-NAPA-02").orElseThrow().getQuantityUnits();

        // BR-01: Sale of 25 units + Transfer 50 units to BR-02
        UUID trfId = UUID.randomUUID();
        SaleRequestDto saleBr1 = new SaleRequestDto(UUID.randomUUID(), "R-BR1-1", "BR-01", "cashier", Instant.now(),
                List.of(new SaleItemDto("MED-001", "B-NAPA-02", UnitLevel.TABLET, 25, 25, new BigDecimal("1.20"), new BigDecimal("30.00"))),
                null, new BigDecimal("30.00"));
        StockTransferDto trfOut = new StockTransferDto(trfId, "BR-01", "BR-02", "MED-001", "B-NAPA-02", 50, null, TransferStatus.DISPATCHED, Instant.now(), null, null);

        syncService.processSyncBatch(new SyncBatchRequest("BR-01", "C-1", 0, List.of(
                new OperationEnvelope(UUID.randomUUID(), "BR-01", OperationType.SALE_CREATED, objectMapper.writeValueAsString(saleBr1), 10, Instant.now()),
                new OperationEnvelope(UUID.randomUUID(), "BR-01", OperationType.STOCK_TRANSFERRED, objectMapper.writeValueAsString(trfOut), 11, Instant.now())
        )));

        // BR-02: Receives 50 units + sells 10 units
        StockTransferDto trfIn = new StockTransferDto(trfId, "BR-01", "BR-02", "MED-001", "B-NAPA-02", 50, 50, TransferStatus.RECEIVED, Instant.now(), Instant.now(), null);
        SaleRequestDto saleBr2 = new SaleRequestDto(UUID.randomUUID(), "R-BR2-1", "BR-02", "cashier", Instant.now(),
                List.of(new SaleItemDto("MED-001", "B-NAPA-02", UnitLevel.TABLET, 10, 10, new BigDecimal("1.20"), new BigDecimal("12.00"))),
                null, new BigDecimal("12.00"));

        syncService.processSyncBatch(new SyncBatchRequest("BR-02", "C-2", 0, List.of(
                new OperationEnvelope(UUID.randomUUID(), "BR-02", OperationType.STOCK_TRANSFERRED, objectMapper.writeValueAsString(trfIn), 10, Instant.now()),
                new OperationEnvelope(UUID.randomUUID(), "BR-02", OperationType.SALE_CREATED, objectMapper.writeValueAsString(saleBr2), 11, Instant.now())
        )));

        // BR-03: Adjustment -5 (damaged) + receipt +100
        StockAdjustmentPayload adjBr3 = new StockAdjustmentPayload("BR-03", "MED-001", "B-NAPA-02", -5, "Damaged", "pharmacist", Instant.now());
        StockReceivePayload rcvBr3 = new StockReceivePayload("BR-03", "MED-001", "B-NAPA-02", "2027-10-10", 100, "0.90", "1.20", Instant.now());

        syncService.processSyncBatch(new SyncBatchRequest("BR-03", "C-3", 0, List.of(
                new OperationEnvelope(UUID.randomUUID(), "BR-03", OperationType.STOCK_ADJUSTED, objectMapper.writeValueAsString(adjBr3), 10, Instant.now()),
                new OperationEnvelope(UUID.randomUUID(), "BR-03", OperationType.STOCK_RECEIVED, objectMapper.writeValueAsString(rcvBr3), 11, Instant.now())
        )));

        assertEquals(startBr1 - 25 - 50, batchRepository.findByBranchIdAndBatchNumber("BR-01", "B-NAPA-02").orElseThrow().getQuantityUnits());
        assertEquals(startBr2 + 50 - 10, batchRepository.findByBranchIdAndBatchNumber("BR-02", "B-NAPA-02").orElseThrow().getQuantityUnits());
        assertEquals(startBr3 - 5 + 100, batchRepository.findByBranchIdAndBatchNumber("BR-03", "B-NAPA-02").orElseThrow().getQuantityUnits());

        assertTrue(analyticsService.verifyBatchReconciliation("BR-01", "MED-001", "B-NAPA-02"));
        assertTrue(analyticsService.verifyBatchReconciliation("BR-02", "MED-001", "B-NAPA-02"));
        assertTrue(analyticsService.verifyBatchReconciliation("BR-03", "MED-001", "B-NAPA-02"));
    }
}
