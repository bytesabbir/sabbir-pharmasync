package com.pharmasync.headoffice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmasync.headoffice.entity.CentralBatchEntity;
import com.pharmasync.headoffice.entity.RegionalPriceListEntity;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.headoffice.service.CentralSyncService;
import com.pharmasync.headoffice.service.RecallManagementService;
import com.pharmasync.shared.command.OperationEnvelope;
import com.pharmasync.shared.dto.SaleItemDto;
import com.pharmasync.shared.dto.SaleRequestDto;
import com.pharmasync.shared.dto.SyncBatchRequest;
import com.pharmasync.shared.dto.SyncBatchResponse;
import com.pharmasync.shared.enums.ConflictType;
import com.pharmasync.shared.enums.OperationType;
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

@SpringBootTest
@ActiveProfiles("test")
class HeadOfficeSyncIntegrationTest {

    @Autowired
    private CentralSyncService syncService;
    @Autowired
    private CentralBatchRepository batchRepository;
    @Autowired
    private RegionalPriceListRepository priceListRepository;
    @Autowired
    private ConflictRecordRepository conflictRepository;
    @Autowired
    private StockCountTaskRepository stockCountTaskRepository;
    @Autowired
    private RecallManagementService recallService;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void idempotentSyncDeduplicatesAndResolvesAllThreeConflictRules() throws Exception {
        // Setup central price change effective 1 hour ago for MED-001 in DHAKA (BR-01)
        RegionalPriceListEntity rp = priceListRepository.findByRegionCodeAndMedicineId("DHAKA", "MED-001").orElseThrow();
        rp.setTabletPrice(new BigDecimal("1.80"));
        rp.setEffectiveAt(Instant.now().minusSeconds(3600));
        priceListRepository.save(rp);

        // Setup recall on B-SEC-01 effective 30 minutes ago
        recallService.issueBatchRecall("B-SEC-01", "MED-003", "Lab quality hold", "admin");

        int initialNapaQty = batchRepository.findByBranchIdAndBatchNumber("BR-01", "B-NAPA-01").orElseThrow().getQuantityUnits();

        // 1. Offline sale at old price (1.20 instead of 1.80) + sale of recalled batch + sale causing negative stock
        UUID opId = UUID.randomUUID();
        UUID saleId = UUID.randomUUID();
        SaleRequestDto sale = new SaleRequestDto(
                saleId,
                "BR-01-CONFLICT-1",
                "BR-01",
                "pharmacist",
                Instant.now(),
                List.of(
                        new SaleItemDto("MED-001", "B-NAPA-01", UnitLevel.TABLET, 5, 5, new BigDecimal("1.20"), new BigDecimal("6.00")),
                        new SaleItemDto("MED-003", "B-SEC-01", UnitLevel.TABLET, 450, 450, new BigDecimal("6.00"), new BigDecimal("2700.00"))
                ),
                null,
                new BigDecimal("2706.00")
        );

        OperationEnvelope envelope = new OperationEnvelope(
                opId, "BR-01", OperationType.SALE_CREATED,
                objectMapper.writeValueAsString(sale), 1L, Instant.now());

        SyncBatchRequest req = new SyncBatchRequest("BR-01", "SYNC-1", 0L, List.of(envelope));
        SyncBatchResponse res1 = syncService.processSyncBatch(req);
        assertEquals(1, res1.acknowledgedOperationIds().size());
        assertEquals(0, res1.duplicateOperationIds().size());

        // Re-sending the exact same operation UUID must be idempotent
        SyncBatchResponse res2 = syncService.processSyncBatch(req);
        assertEquals(0, res2.acknowledgedOperationIds().size());
        assertEquals(1, res2.duplicateOperationIds().size());

        CentralBatchEntity napaAfter = batchRepository.findByBranchIdAndBatchNumber("BR-01", "B-NAPA-01").orElseThrow();
        assertEquals(initialNapaQty - 5, napaAfter.getQuantityUnits());

        CentralBatchEntity secloAfter = batchRepository.findByBranchIdAndBatchNumber("BR-01", "B-SEC-01").orElseThrow();
        assertTrue(secloAfter.getQuantityUnits() < 0, "Negative stock must not be silently overwritten");
        assertTrue(secloAfter.isDiscrepancyFlagged());

        var conflicts = conflictRepository.findAll();
        assertTrue(conflicts.stream().anyMatch(c -> c.getConflictType() == ConflictType.OLD_PRICE_SALE));
        assertTrue(conflicts.stream().anyMatch(c -> c.getConflictType() == ConflictType.OFFLINE_RECALL_SALE));
        assertTrue(conflicts.stream().anyMatch(c -> c.getConflictType() == ConflictType.NEGATIVE_STOCK));
        assertFalse(stockCountTaskRepository.findAll().isEmpty());
    }
}
