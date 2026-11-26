# PharmaSync Architecture Documentation

## 1. Multi-Module Overview
PharmaSync is a Maven multi-module Java 21 / Spring Boot 3.3.5 solution structured into three modules:
- `shared-domain`: Framework-agnostic DTOs, enums, Composite pack hierarchy (`Box -> Strip -> Tablet`), Command envelopes, and domain validation rules.
- `branch-app`: Offline-first Branch POS application (Port 8081/8082/8083) backed by embedded file-based H2 database and a Transactional Outbox.
- `head-office-app`: Central Pharmacy Chain Governance & Synchronization server (Port 8080) backed by PostgreSQL.

## 2. System Architecture Diagram

```mermaid
flowchart LR
    subgraph Branch1["Branch 1 (Port 8081)"]
        POS1["Thymeleaf POS & REST"] --> SVC1["Unit of Work Services"]
        SVC1 --> H2_1[("H2 File DB\n(Local + Outbox)")]
        SYNC1["OutboxSyncService\n(RestClient)"] --> H2_1
    end

    subgraph Branch2["Branch 2 (Port 8082)"]
        SVC2["Unit of Work Services"] --> H2_2[("H2 File DB")]
        SYNC2["OutboxSyncService"] --> H2_2
    end

    subgraph HeadOffice["Head Office (Port 8080)"]
        API["/api/sync/push & pull\n(Device Auth Filter)"] --> CSYNC["CentralSyncService\n(Idempotent + Conflicts)"]
        CSYNC --> PG[("PostgreSQL\npharmasync_ho")]
        HOUI["Central Dashboard\n(Thymeleaf)"] --> PG
    end

    SYNC1 -- "JSON Batches + UUID Ack" --> API
    SYNC2 -- "JSON Batches + UUID Ack" --> API
```

## 3. Synchronization & Resumable Outbox Sequence

```mermaid
sequenceDiagram
    participant Cashier
    participant POS as PosCheckoutService
    participant H2 as Local H2 (Sales + Outbox)
    participant Sync as OutboxSyncService
    participant HO as Head Office /api/sync

    Cashier->>POS: Checkout (Box/Strip/Tablet + Rx)
    POS->>POS: Validate Rx & Pick FEFO Batches
    POS->>H2: ACID Commit (Sale + Movement + OutboxEvent PENDING)
    POS-->>Cashier: Print Mock Receipt
    Note over Sync,HO: Later when online...
    Sync->>H2: Fetch PENDING/FAILED batch (max 100)
    Sync->>HO: POST /api/sync/push (OperationEnvelopes)
    HO->>HO: Deduplicate by operationId UUID
    HO->>HO: Run Conflict Strategies (OldPrice, NegativeStock, OfflineRecall)
    HO-->>Sync: SyncBatchResponse (acknowledgedOperationIds)
    Sync->>H2: Mark ACKNOWLEDGED & advance lastAckSequence
    Sync->>HO: GET /api/sync/pull?branchId=...
    HO-->>Sync: CatalogueDeltaDto (Medicines, Prices, Recalls, Transfers)
    Sync->>H2: Notify Observers (Update Prices & Block Recalled Batches)
```

## 4. Batch State Diagram (State Pattern)

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : Stock Received
    ACTIVE --> EXPIRED : expiryDate < today
    ACTIVE --> QUARANTINED : Quality Hold
    ACTIVE --> RECALLED : Head Office Recall
    QUARANTINED --> RECALLED : Head Office Recall
    QUARANTINED --> EXPIRED : expiryDate < today
```

## 5. Design Patterns Implemented
1. **Command Pattern**: `BranchOperationCommand` / `OperationEnvelope` (`shared-domain`).
2. **Strategy Pattern**: `FefoBatchPickingStrategy` (`branch-app`) and `ConflictResolutionStrategy` (`head-office-app`).
3. **State Pattern**: `BatchState` (`ActiveBatchState`, `QuarantinedBatchState`, `RecalledBatchState`, `ExpiredBatchState`).
4. **Composite Pattern**: `PackComponent` (`BoxPack` -> `StripPack` -> `TabletUnit`).
5. **Observer Pattern**: `CatalogueUpdatePublisher` -> `LocalInventoryObserver`.
6. **Repository Pattern**: Spring Data JPA repositories in both apps.
7. **Unit of Work**: `@Transactional` boundaries in `PosCheckoutService`, `ReturnService`, `StockManagementService`, `BranchTransferService`, `CentralSyncService`.
8. **Adapter Pattern**: `BarcodeScannerAdapter` (`MockBarcodeScannerAdapter`) and `ReceiptPrinterAdapter` (`MockReceiptPrinterAdapter`).
