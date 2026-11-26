package com.pharmasync.headoffice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmasync.headoffice.repository.SyncAcknowledgementRepository;
import com.pharmasync.headoffice.service.CentralSyncService;
import com.pharmasync.shared.command.OperationEnvelope;
import com.pharmasync.shared.dto.SaleItemDto;
import com.pharmasync.shared.dto.SaleRequestDto;
import com.pharmasync.shared.dto.SyncBatchRequest;
import com.pharmasync.shared.dto.SyncBatchResponse;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.UnitLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * QA5: Simulates synchronizing 800 sales in resumable batches with a halfway interruption
 * and verifies zero re-processing of acknowledged operations.
 */
@SpringBootTest
@ActiveProfiles("test")
class Qa5LowBandwidthResumeTest {

    @Autowired
    private CentralSyncService syncService;
    @Autowired
    private SyncAcknowledgementRepository ackRepository;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void synchronize800SalesWithHalfwayInterruptionAndResume() throws Exception {
        List<OperationEnvelope> all800 = new ArrayList<>(800);
        for (int i = 1; i <= 800; i++) {
            SaleRequestDto sale = new SaleRequestDto(
                    UUID.randomUUID(),
                    "QA5-" + i + "-" + UUID.randomUUID().toString().substring(0, 4),
                    "BR-03",
                    "cashier",
                    Instant.now(),
                    List.of(new SaleItemDto("MED-001", "B-NAPA-02", UnitLevel.TABLET, 1, 1, new BigDecimal("1.20"), new BigDecimal("1.20"))),
                    null,
                    new BigDecimal("1.20")
            );
            all800.add(new OperationEnvelope(
                    UUID.randomUUID(), "BR-03", OperationType.SALE_CREATED,
                    objectMapper.writeValueAsString(sale), 1000L + i, Instant.now()
            ));
        }

        long countBefore = ackRepository.countByBranchId("BR-03");
        long t0 = System.currentTimeMillis();

        // Phase 1: Sync first 4 batches (400 operations), then simulate link drop
        for (int offset = 0; offset < 400; offset += 100) {
            SyncBatchResponse res = syncService.processSyncBatch(
                    new SyncBatchRequest("BR-03", "QA5-B-" + offset, offset, all800.subList(offset, offset + 100)));
            assertEquals(100, res.acknowledgedOperationIds().size());
        }

        // Phase 2: Resume from offset 400 after reconnection (also test duplicate protection on batch 300..400)
        SyncBatchResponse dupCheck = syncService.processSyncBatch(
                new SyncBatchRequest("BR-03", "QA5-REPLAY", 400, all800.subList(300, 400)));
        assertEquals(0, dupCheck.acknowledgedOperationIds().size());
        assertEquals(100, dupCheck.duplicateOperationIds().size());

        for (int offset = 400; offset < 800; offset += 100) {
            SyncBatchResponse res = syncService.processSyncBatch(
                    new SyncBatchRequest("BR-03", "QA5-B-" + offset, offset, all800.subList(offset, offset + 100)));
            assertEquals(100, res.acknowledgedOperationIds().size());
        }

        long elapsedMs = System.currentTimeMillis() - t0;
        long countAfter = ackRepository.countByBranchId("BR-03");

        assertEquals(800, countAfter - countBefore);
        assertTrue(elapsedMs < 60_000, "800 operations took " + elapsedMs + " ms (target <60,000 ms)");
    }
}
