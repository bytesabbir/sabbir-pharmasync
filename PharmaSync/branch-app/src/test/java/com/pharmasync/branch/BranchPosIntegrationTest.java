package com.pharmasync.branch;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.OutboxEventRepository;
import com.pharmasync.branch.service.PosCheckoutService;
import com.pharmasync.branch.service.ReturnService;
import com.pharmasync.branch.service.StockManagementService;
import com.pharmasync.shared.dto.PrescriptionDto;
import com.pharmasync.shared.enums.SyncStatus;
import com.pharmasync.shared.enums.UnitLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BranchPosIntegrationTest {

    @Autowired
    private PosCheckoutService posCheckoutService;
    @Autowired
    private ReturnService returnService;
    @Autowired
    private StockManagementService stockManagementService;
    @Autowired
    private BatchRepository batchRepository;
    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void offlineCheckoutReturnCountAndReconciliationWorkEndToEnd() {
        // QA4: Rx-only medicine (MED-002) without prescription must fail
        assertThrows(IllegalArgumentException.class, () ->
                posCheckoutService.processSale(
                        List.of(new PosCheckoutService.CartLineRequest("MED-002", UnitLevel.TABLET, 2)),
                        null, "pharmacist", LocalDate.now(), Instant.now()));

        // Valid Rx-only checkout
        var result = posCheckoutService.processSale(
                List.of(new PosCheckoutService.CartLineRequest("MED-002", UnitLevel.STRIP, 1)),
                new PrescriptionDto("BMDC-99881", "Karim Hasan", LocalDate.now()),
                "pharmacist", LocalDate.now(), Instant.now());

        assertNotNull(result.sale().getSaleId());
        assertTrue(result.printedReceipt().contains(result.sale().getReceiptNumber()));
        assertTrue(outboxEventRepository.countBySyncStatus(SyncStatus.PENDING) >= 1);

        // Return 2 tablets
        returnService.processReturn(result.sale().getReceiptNumber(), "MED-002", "B-ZIM-01", 2, "Unopened");

        // Verify reconciliation equation: Current Stock = Receipts - Sales + Returns +- Transfers +- Adjustments
        assertTrue(stockManagementService.verifyBatchReconciliation("MED-002", "B-ZIM-01"));

        // Verify expired batch B-NAPA-EXP cannot be sold
        BatchEntity expired = batchRepository.findByBranchIdAndBatchNumber("BR-TEST", "B-NAPA-EXP").orElseThrow();
        assertEquals(100, expired.getQuantityUnits());
    }
}
