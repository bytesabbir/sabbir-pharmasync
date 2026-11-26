# PharmaSync REST API Documentation

## Branch POS & Sync APIs (Port 8081)
Authenticated via Branch Session (Form Login: `pharmacist` / `pharma123`).

### 1. Barcode Lookup (`< 50 ms`)
- **GET** `/api/pos/barcode/{code}`
- **Response `200 OK`**:
```json
{
  "medicineId": "MED-001",
  "brandName": "Napa",
  "genericName": "Paracetamol",
  "strength": "500mg",
  "prescriptionOnly": false,
  "stripsPerBox": 10,
  "tabletsPerStrip": 10,
  "tabletPrice": 1.20,
  "stripPrice": 12.00,
  "boxPrice": 120.00,
  "availableSafeUnits": 900
}
```

### 2. Offline POS Checkout
- **POST** `/api/pos/checkout`
- **Body**:
```json
{
  "items": [
    { "medicineId": "MED-002", "unitLevel": "STRIP", "quantity": 1 }
  ],
  "prescription": {
    "prescriberRegNo": "BMDC-45210",
    "patientName": "Rahim Uddin",
    "prescriptionDate": "2026-11-26"
  }
}
```

### 3. Simulate Offline / Reconnect
- **POST** `/api/sync/offline?offline=true|false`

### 4. Trigger Synchronization
- **POST** `/api/sync/trigger?maxBatches=2147483647`

---

## Head Office Synchronization APIs (Port 8080)
Protected by `BranchDeviceAuthFilter` requiring headers:
- `X-Branch-Id`: e.g. `BR-01`
- `X-Device-Secret`: e.g. `branch-01-secret`

### 1. Idempotent Operation Batch Push
- **POST** `/api/sync/push`
- **Body**: `SyncBatchRequest` containing `branchId`, `batchSyncId`, `lastAckSequence`, and `List<OperationEnvelope>`.
- **Response**: `SyncBatchResponse` listing `acknowledgedOperationIds`, `duplicateOperationIds`, `highestAckSequence`, and `conflictsDetected`.

### 2. Pull Central Catalogue, Prices, Recalls & Incoming Transfers
- **GET** `/api/sync/pull?branchId=BR-01`
- **Response**: `CatalogueDeltaDto` containing central medicines, regional price updates, active batch recalls, and pending incoming transfers.
