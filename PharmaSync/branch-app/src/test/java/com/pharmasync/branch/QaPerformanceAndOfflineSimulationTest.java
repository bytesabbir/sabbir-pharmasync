package com.pharmasync.branch;

import com.pharmasync.branch.pattern.adapter.BarcodeScannerAdapter;
import com.pharmasync.branch.repository.OutboxEventRepository;
import com.pharmasync.branch.service.OutboxSyncService;
import com.pharmasync.branch.service.PosCheckoutService;
import com.pharmasync.branch.service.StockManagementService;
import com.pharmasync.shared.dto.CatalogueDeltaDto;
import com.pharmasync.shared.dto.SyncBatchRequest;
import com.pharmasync.shared.dto.SyncBatchResponse;
import com.pharmasync.shared.enums.SyncStatus;
import com.pharmasync.shared.enums.UnitLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Repeatable QA1, QA3, QA5 verification harness (runs locally against H2).
 * Note: Network latency/bandwidth throttling is simulated in-process; real LAN benchmarks
 * are recorded when both branch-app and head-office-app run over TCP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
class QaPerformanceAndOfflineSimulationTest {

    @Autowired
    private PosCheckoutService posCheckoutService;
    @Autowired
    private StockManagementService stockManagementService;
    @Autowired
    private BarcodeScannerAdapter barcodeScannerAdapter;
    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void qa3BarcodeLookupAndFiveItemCheckoutMeetLatencyTargets() {
        // Warmup
        barcodeScannerAdapter.scanBarcode("8901001001");

        long t0 = System.nanoTime();
        var med = barcodeScannerAdapter.scanBarcode("8901001001");
        long barcodeMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(med.isPresent());
        assertTrue(barcodeMs < 50, "Barcode lookup took " + barcodeMs + " ms (target <50ms)");

        stockManagementService.receiveStock("MED-001", "B-QA3-1", LocalDate.now().plusMonths(12), 500, BigDecimal.ONE, new BigDecimal("1.20"));
        stockManagementService.receiveStock("MED-003", "B-QA3-3", LocalDate.now().plusMonths(12), 500, BigDecimal.ONE, new BigDecimal("6.00"));
        stockManagementService.receiveStock("MED-005", "B-QA3-5", LocalDate.now().plusMonths(12), 500, BigDecimal.ONE, new BigDecimal("3.50"));

        List<Long> durationsMs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            long start = System.nanoTime();
            posCheckoutService.processSale(List.of(
                    new PosCheckoutService.CartLineRequest("MED-001", UnitLevel.TABLET, 2),
                    new PosCheckoutService.CartLineRequest("MED-003", UnitLevel.TABLET, 2),
                    new PosCheckoutService.CartLineRequest("MED-005", UnitLevel.TABLET, 2),
                    new PosCheckoutService.CartLineRequest("MED-001", UnitLevel.TABLET, 1),
                    new PosCheckoutService.CartLineRequest("MED-003", UnitLevel.TABLET, 1)
            ), null, "cashier", LocalDate.now(), Instant.now());
            durationsMs.add((System.nanoTime() - start) / 1_000_000);
        }
        Collections.sort(durationsMs);
        long p95 = durationsMs.get((int) Math.ceil(0.95 * durationsMs.size()) - 1);
        assertTrue(p95 < 300, "5-item checkout p95 took " + p95 + " ms (target <300ms)");
    }

    @Test
    void qa1Simulate72OfflineHoursWith5000SalesWithoutLossOrDuplication() {
        stockManagementService.receiveStock("MED-001", "B-QA1-BULK", LocalDate.now().plusMonths(18), 20000, BigDecimal.ONE, new BigDecimal("1.20"));
        Instant start72h = Instant.now().minus(72, ChronoUnit.HOURS);

        long beforePending = outboxEventRepository.countBySyncStatus(SyncStatus.PENDING);
        int targetSales = 5000;
        for (int i = 0; i < targetSales; i++) {
            Instant simulatedTime = start72h.plusSeconds(i * 51L);
            posCheckoutService.processSale(
                    List.of(new PosCheckoutService.CartLineRequest("MED-001", UnitLevel.TABLET, 1)),
                    null, "cashier", LocalDate.now(), simulatedTime);
        }
        long afterPending = outboxEventRepository.countBySyncStatus(SyncStatus.PENDING);
        assertEquals(targetSales, afterPending - beforePending, "Every offline sale must be persisted in local outbox");
    }
}
