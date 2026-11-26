export type BatchStatus = 'ACTIVE' | 'QUARANTINED' | 'RECALLED' | 'EXPIRED';
export type UnitLevel = 'BOX' | 'STRIP' | 'TABLET';
export type OperationType =
  | 'SALE_CREATED'
  | 'SALE_RETURNED'
  | 'STOCK_RECEIVED'
  | 'STOCK_ADJUSTED'
  | 'STOCK_TRANSFERRED';
export type SyncStatus = 'PENDING' | 'ACKNOWLEDGED';
export type ConflictType =
  | 'OLD_PRICE_SALE'
  | 'NEGATIVE_STOCK'
  | 'OFFLINE_RECALL_SALE'
  | 'TRANSFER_DISCREPANCY';

export interface Medicine {
  medicineId: string;
  genericName: string;
  brandName: string;
  strength: string;
  dosageForm: string;
  prescriptionOnly: boolean;
  barcode: string;
  stripsPerBox: number;
  tabletsPerStrip: number;
  baseTabletPrice: number;
  supplierLeadTimeDays: number;
  safetyStockUnits: number;
}

export interface Batch {
  batchNumber: string;
  medicineId: string;
  branchId: string;
  expiryDate: string; // YYYY-MM-DD
  quantityUnits: number;
  purchasePrice: number;
  sellingPrice: number;
  status: BatchStatus;
}

export interface Prescription {
  prescriberRegNo: string;
  patientName: string;
  prescriptionDate: string;
}

export interface SaleItem {
  medicineId: string;
  batchNumber: string;
  unitLevel: UnitLevel;
  requestedQuantity: number;
  baseUnitsDeducted: number;
  unitPrice: number;
  lineTotal: number;
}

export interface SaleRecord {
  saleId: string;
  receiptNumber: string;
  branchId: string;
  cashierUsername: string;
  soldAt: string;
  items: SaleItem[];
  prescription?: Prescription;
  totalAmount: number;
}

export interface OutboxEvent {
  operationId: string;
  branchId: string;
  operationType: OperationType;
  sequenceNumber: number;
  createdAt: string;
  syncStatus: SyncStatus;
  payload: unknown;
}

export interface StockMovement {
  branchId: string;
  medicineId: string;
  batchNumber: string;
  movementType: 'RECEIPT' | 'SALE' | 'RETURN' | 'TRANSFER_IN' | 'TRANSFER_OUT' | 'ADJUSTMENT';
  signedDeltaUnits: number;
  referenceId: string;
  occurredAt: string;
}

export interface RecallNotice {
  recallId: string;
  batchNumber: string;
  medicineId: string;
  reason: string;
  recalledAt: string;
  issuedBy: string;
}

export interface ConflictRecord {
  conflictId: string;
  branchId: string;
  conflictType: ConflictType;
  medicineId: string;
  batchNumber: string;
  referenceReceipt: string;
  affectedUnits: number;
  financialDifference: number;
  description: string;
  resolved: boolean;
  detectedAt: string;
}

export interface StockCountTask {
  taskId: string;
  branchId: string;
  medicineId: string;
  batchNumber: string;
  negativeStockUnits: number;
  reason: string;
  status: 'OPEN' | 'RESOLVED';
  createdAt: string;
}

export interface StockTransfer {
  transferId: string;
  sourceBranchId: string;
  destinationBranchId: string;
  medicineId: string;
  batchNumber: string;
  dispatchedQuantityUnits: number;
  receivedQuantityUnits?: number;
  status: 'DISPATCHED' | 'IN_TRANSIT' | 'RECEIVED';
  dispatchedAt: string;
  receivedAt?: string;
  discrepancyNote?: string;
}

export interface RegionalPrice {
  regionCode: string;
  medicineId: string;
  tabletPrice: number;
  effectiveAt: string;
}

export interface BranchState {
  branchId: string;
  name: string;
  regionCode: string;
  isOffline: boolean;
  nextSequenceNumber: number;
  lastAckSequenceNumber: number;
  lastSyncAt?: string;
  batches: Batch[];
  sales: SaleRecord[];
  outbox: OutboxEvent[];
  movements: StockMovement[];
  recallsReceived: RecallNotice[];
  localPrices: Record<string, number>;
}

export interface HeadOfficeState {
  medicines: Medicine[];
  regionalPrices: RegionalPrice[];
  centralBatches: Batch[];
  centralSales: SaleRecord[];
  acknowledgedOperationIds: string[];
  recalls: RecallNotice[];
  conflicts: ConflictRecord[];
  stockCountTasks: StockCountTask[];
  transfers: StockTransfer[];
  centralMovements: StockMovement[];
  branchLastSync: Record<string, { lastSyncAt?: string; lastAckSeq: number; pendingCount: number }>;
}

export interface PharmaSyncWorld {
  branches: Record<string, BranchState>;
  headOffice: HeadOfficeState;
}

let idCounter = 100;
function nextUuid(prefix: string): string {
  idCounter += 1;
  return `${prefix}-${idCounter}-${Math.random().toString(36).slice(2, 7)}`;
}

export function toBaseTablets(
  quantity: number,
  unitLevel: UnitLevel,
  stripsPerBox: number,
  tabletsPerStrip: number
): number {
  if (quantity <= 0) {
    throw new Error('Quantity must be at least 1.');
  }
  switch (unitLevel) {
    case 'TABLET':
      return quantity;
    case 'STRIP':
      return quantity * tabletsPerStrip;
    case 'BOX':
      return quantity * stripsPerBox * tabletsPerStrip;
  }
}

export function unitPriceForLevel(
  baseTabletPrice: number,
  unitLevel: UnitLevel,
  stripsPerBox: number,
  tabletsPerStrip: number
): number {
  const mult = toBaseTablets(1, unitLevel, stripsPerBox, tabletsPerStrip);
  return Number((baseTabletPrice * mult).toFixed(2));
}

export function validatePrescription(requiresPrescription: boolean, rx?: Prescription): void {
  if (!requiresPrescription) return;
  if (!rx || !rx.prescriberRegNo.trim() || !rx.patientName.trim() || !rx.prescriptionDate.trim()) {
    throw new Error('Prescription-only medicine requires Prescriber Reg No, Patient Name, and Prescription Date.');
  }
}

export function pickFefoBatches(
  batches: Batch[],
  medicineId: string,
  requiredBaseUnits: number,
  todayIso: string
): Array<{ batch: Batch; unitsPicked: number }> {
  const eligible = batches
    .filter(
      (b) =>
        b.medicineId === medicineId &&
        b.status === 'ACTIVE' &&
        b.quantityUnits > 0 &&
        b.expiryDate >= todayIso
    )
    .sort((a, b) => a.expiryDate.localeCompare(b.expiryDate) || a.batchNumber.localeCompare(b.batchNumber));

  let remaining = requiredBaseUnits;
  const picks: Array<{ batch: Batch; unitsPicked: number }> = [];

  for (const batch of eligible) {
    if (remaining === 0) break;
    const take = Math.min(remaining, batch.quantityUnits);
    if (take > 0) {
      picks.push({ batch, unitsPicked: take });
      remaining -= take;
    }
  }

  if (remaining > 0) {
    const avail = eligible.reduce((s, b) => s + b.quantityUnits, 0);
    throw new Error(
      `Insufficient safe stock (FEFO). Requested ${requiredBaseUnits} base units, safe available: ${avail}.`
    );
  }
  return picks;
}

export function calculateReorderPoint(
  total30DaySalesUnits: number,
  supplierLeadTimeDays: number,
  safetyStockUnits: number,
  currentAvailableUnits: number
) {
  const avgDailySales = Number((total30DaySalesUnits / 30).toFixed(2));
  const reorderPointUnits = Math.ceil(avgDailySales * supplierLeadTimeDays) + safetyStockUnits;
  const suggestedOrderUnits = Math.max(0, reorderPointUnits - currentAvailableUnits);
  return { avgDailySales, reorderPointUnits, suggestedOrderUnits };
}

export function verifyReconciliationEquation(
  currentStock: number,
  movements: StockMovement[]
): boolean {
  let receipts = 0;
  let sales = 0;
  let returns = 0;
  let tIn = 0;
  let tOut = 0;
  let adj = 0;

  for (const m of movements) {
    if (m.movementType === 'RECEIPT') receipts += m.signedDeltaUnits;
    if (m.movementType === 'SALE') sales += Math.abs(m.signedDeltaUnits);
    if (m.movementType === 'RETURN') returns += m.signedDeltaUnits;
    if (m.movementType === 'TRANSFER_IN') tIn += m.signedDeltaUnits;
    if (m.movementType === 'TRANSFER_OUT') tOut += Math.abs(m.signedDeltaUnits);
    if (m.movementType === 'ADJUSTMENT') adj += m.signedDeltaUnits;
  }

  const expected = receipts - sales + returns + (tIn - tOut) + adj;
  return currentStock === expected;
}

export function createInitialWorld(todayIso = '2026-11-26'): PharmaSyncWorld {
  const addDays = (days: number): string => {
    const d = new Date(`${todayIso}T00:00:00Z`);
    d.setUTCDate(d.getUTCDate() + days);
    return d.toISOString().slice(0, 10);
  };

  const medicines: Medicine[] = [
    {
      medicineId: 'MED-001',
      genericName: 'Paracetamol',
      brandName: 'Napa',
      strength: '500mg',
      dosageForm: 'Tablet',
      prescriptionOnly: false,
      barcode: '8901001001',
      stripsPerBox: 10,
      tabletsPerStrip: 10,
      baseTabletPrice: 1.2,
      supplierLeadTimeDays: 4,
      safetyStockUnits: 150,
    },
    {
      medicineId: 'MED-002',
      genericName: 'Azithromycin',
      brandName: 'Zimax',
      strength: '500mg',
      dosageForm: 'Tablet',
      prescriptionOnly: true,
      barcode: '8901001002',
      stripsPerBox: 5,
      tabletsPerStrip: 6,
      baseTabletPrice: 35.0,
      supplierLeadTimeDays: 5,
      safetyStockUnits: 60,
    },
    {
      medicineId: 'MED-003',
      genericName: 'Omeprazole',
      brandName: 'Seclo',
      strength: '20mg',
      dosageForm: 'Capsule',
      prescriptionOnly: false,
      barcode: '8901001003',
      stripsPerBox: 10,
      tabletsPerStrip: 10,
      baseTabletPrice: 6.0,
      supplierLeadTimeDays: 3,
      safetyStockUnits: 100,
    },
    {
      medicineId: 'MED-004',
      genericName: 'Cefixime',
      brandName: 'Cef-3',
      strength: '200mg',
      dosageForm: 'Capsule',
      prescriptionOnly: true,
      barcode: '8901001004',
      stripsPerBox: 5,
      tabletsPerStrip: 6,
      baseTabletPrice: 42.0,
      supplierLeadTimeDays: 6,
      safetyStockUnits: 50,
    },
    {
      medicineId: 'MED-005',
      genericName: 'Metformin',
      brandName: 'Comet',
      strength: '500mg',
      dosageForm: 'Tablet',
      prescriptionOnly: false,
      barcode: '8901001005',
      stripsPerBox: 10,
      tabletsPerStrip: 10,
      baseTabletPrice: 3.5,
      supplierLeadTimeDays: 4,
      safetyStockUnits: 120,
    },
  ];

  const branchDefs = [
    { branchId: 'BR-01', name: 'Dhaka Dhanmondi Branch', regionCode: 'DHAKA' },
    { branchId: 'BR-02', name: 'Chattogram GEC Branch', regionCode: 'CHATTOGRAM' },
    { branchId: 'BR-03', name: 'Sylhet Zindabazar Branch', regionCode: 'SYLHET' },
  ];

  const makeBatches = (branchId: string): Batch[] => [
    {
      batchNumber: 'B-NAPA-01',
      medicineId: 'MED-001',
      branchId,
      expiryDate: addDays(45),
      quantityUnits: 300,
      purchasePrice: 0.9,
      sellingPrice: 1.2,
      status: 'ACTIVE',
    },
    {
      batchNumber: 'B-NAPA-02',
      medicineId: 'MED-001',
      branchId,
      expiryDate: addDays(320),
      quantityUnits: 600,
      purchasePrice: 0.9,
      sellingPrice: 1.2,
      status: 'ACTIVE',
    },
    {
      batchNumber: 'B-NAPA-EXP',
      medicineId: 'MED-001',
      branchId,
      expiryDate: addDays(-10),
      quantityUnits: 100,
      purchasePrice: 0.9,
      sellingPrice: 1.2,
      status: 'EXPIRED',
    },
    {
      batchNumber: 'B-ZIM-01',
      medicineId: 'MED-002',
      branchId,
      expiryDate: addDays(75),
      quantityUnits: 90,
      purchasePrice: 28.0,
      sellingPrice: 35.0,
      status: 'ACTIVE',
    },
    {
      batchNumber: 'B-SEC-01',
      medicineId: 'MED-003',
      branchId,
      expiryDate: addDays(210),
      quantityUnits: 400,
      purchasePrice: 4.5,
      sellingPrice: 6.0,
      status: 'ACTIVE',
    },
    {
      batchNumber: 'B-CEF-01',
      medicineId: 'MED-004',
      branchId,
      expiryDate: addDays(60),
      quantityUnits: 60,
      purchasePrice: 34.0,
      sellingPrice: 42.0,
      status: 'ACTIVE',
    },
    {
      batchNumber: 'B-COM-01',
      medicineId: 'MED-005',
      branchId,
      expiryDate: addDays(190),
      quantityUnits: 500,
      purchasePrice: 2.5,
      sellingPrice: 3.5,
      status: 'ACTIVE',
    },
  ];

  const branches: Record<string, BranchState> = {};
  const centralBatches: Batch[] = [];
  const centralMovements: StockMovement[] = [];
  const branchLastSync: HeadOfficeState['branchLastSync'] = {};
  const regionalPrices: RegionalPrice[] = [];

  for (const bDef of branchDefs) {
    const localPrices: Record<string, number> = {};
    for (const m of medicines) {
      localPrices[m.medicineId] = m.baseTabletPrice;
      regionalPrices.push({
        regionCode: bDef.regionCode,
        medicineId: m.medicineId,
        tabletPrice: m.baseTabletPrice,
        effectiveAt: `${todayIso}T00:00:00Z`,
      });
    }
    const batches = makeBatches(bDef.branchId);
    const movements: StockMovement[] = batches.map((b) => ({
      branchId: bDef.branchId,
      medicineId: b.medicineId,
      batchNumber: b.batchNumber,
      movementType: 'RECEIPT',
      signedDeltaUnits: b.quantityUnits,
      referenceId: 'OPENING-STOCK',
      occurredAt: `${todayIso}T00:00:00Z`,
    }));

    branches[bDef.branchId] = {
      branchId: bDef.branchId,
      name: bDef.name,
      regionCode: bDef.regionCode,
      isOffline: false,
      nextSequenceNumber: 1,
      lastAckSequenceNumber: 0,
      batches: structuredClone(batches),
      sales: [],
      outbox: [],
      movements,
      recallsReceived: [],
      localPrices,
    };

    centralBatches.push(...structuredClone(batches));
    centralMovements.push(...structuredClone(movements));
    branchLastSync[bDef.branchId] = { lastAckSeq: 0, pendingCount: 0 };
  }

  return {
    branches,
    headOffice: {
      medicines,
      regionalPrices,
      centralBatches,
      centralSales: [],
      acknowledgedOperationIds: [],
      recalls: [],
      conflicts: [],
      stockCountTasks: [],
      transfers: [],
      centralMovements,
      branchLastSync,
    },
  };
}

export function processBranchSale(
  world: PharmaSyncWorld,
  branchId: string,
  cartLines: Array<{ medicineId: string; unitLevel: UnitLevel; quantity: number }>,
  prescription: Prescription | undefined,
  todayIso: string,
  soldAtIso?: string
): { world: PharmaSyncWorld; sale: SaleRecord; receiptText: string } {
  if (cartLines.length === 0) {
    throw new Error('Cart is empty.');
  }

  const next = structuredClone(world);
  const branch = next.branches[branchId];
  if (!branch) throw new Error(`Unknown branch ${branchId}`);

  const timestamp = soldAtIso ?? new Date().toISOString();
  let requiresRx = false;
  let totalAmount = 0;
  const saleItems: SaleItem[] = [];

  for (const line of cartLines) {
    const med = next.headOffice.medicines.find((m) => m.medicineId === line.medicineId);
    if (!med) throw new Error(`Unknown medicine ${line.medicineId}`);
    if (med.prescriptionOnly) requiresRx = true;

    const baseUnits = toBaseTablets(line.quantity, line.unitLevel, med.stripsPerBox, med.tabletsPerStrip);
    const slices = pickFefoBatches(branch.batches, med.medicineId, baseUnits, todayIso);

    for (const slice of slices) {
      slice.batch.quantityUnits -= slice.unitsPicked;
      const unitPrice = branch.localPrices[med.medicineId] ?? slice.batch.sellingPrice;
      const lineTotal = Number((unitPrice * slice.unitsPicked).toFixed(2));
      totalAmount = Number((totalAmount + lineTotal).toFixed(2));

      saleItems.push({
        medicineId: med.medicineId,
        batchNumber: slice.batch.batchNumber,
        unitLevel: line.unitLevel,
        requestedQuantity: line.quantity,
        baseUnitsDeducted: slice.unitsPicked,
        unitPrice,
        lineTotal,
      });

      branch.movements.push({
        branchId,
        medicineId: med.medicineId,
        batchNumber: slice.batch.batchNumber,
        movementType: 'SALE',
        signedDeltaUnits: -slice.unitsPicked,
        referenceId: '', // filled below
        occurredAt: timestamp,
      });
    }
  }

  validatePrescription(requiresRx, prescription);

  const saleId = nextUuid('sale');
  const receiptNumber = `${branchId}-${saleId.toUpperCase()}`;
  for (const mv of branch.movements) {
    if (mv.referenceId === '') mv.referenceId = receiptNumber;
  }

  const sale: SaleRecord = {
    saleId,
    receiptNumber,
    branchId,
    cashierUsername: 'pharmacist',
    soldAt: timestamp,
    items: saleItems,
    prescription: prescription?.prescriberRegNo ? prescription : undefined,
    totalAmount,
  };

  branch.sales.unshift(sale);

  const seq = branch.nextSequenceNumber;
  branch.nextSequenceNumber += 1;
  branch.outbox.push({
    operationId: nextUuid('op'),
    branchId,
    operationType: 'SALE_CREATED',
    sequenceNumber: seq,
    createdAt: timestamp,
    syncStatus: 'PENDING',
    payload: sale,
  });

  next.headOffice.branchLastSync[branchId].pendingCount = branch.outbox.filter(
    (o) => o.syncStatus === 'PENDING'
  ).length;

  const receiptLines = [
    '========================================',
    '         PHARMASYNC POS RECEIPT         ',
    `Branch  : ${branchId} (${branch.name})`,
    `Receipt : ${receiptNumber}`,
    `Sold At : ${timestamp}`,
    sale.prescription
      ? `Rx      : ${sale.prescription.prescriberRegNo} · ${sale.prescription.patientName}`
      : 'Type    : OTC Sale',
    '----------------------------------------',
    ...saleItems.map(
      (i) => `${i.medicineId} [${i.batchNumber}] x${i.baseUnitsDeducted} base @ ${i.unitPrice} = BDT ${i.lineTotal.toFixed(2)}`
    ),
    '----------------------------------------',
    `TOTAL   : BDT ${totalAmount.toFixed(2)}`,
    '========================================',
  ];

  return { world: next, sale, receiptText: receiptLines.join('\n') };
}

export function issueCentralRecall(
  world: PharmaSyncWorld,
  batchNumber: string,
  medicineId: string,
  reason: string,
  recalledAtIso?: string
): PharmaSyncWorld {
  const next = structuredClone(world);
  const recall: RecallNotice = {
    recallId: nextUuid('RCL').toUpperCase(),
    batchNumber,
    medicineId,
    reason,
    recalledAt: recalledAtIso ?? new Date().toISOString(),
    issuedBy: 'admin',
  };
  next.headOffice.recalls.unshift(recall);
  for (const b of next.headOffice.centralBatches) {
    if (b.batchNumber === batchNumber) {
      b.status = 'RECALLED';
    }
  }
  return next;
}

export function updateRegionalPrice(
  world: PharmaSyncWorld,
  regionCode: string,
  medicineId: string,
  newTabletPrice: number,
  effectiveAtIso?: string
): PharmaSyncWorld {
  const next = structuredClone(world);
  const existing = next.headOffice.regionalPrices.find(
    (p) => p.regionCode === regionCode && p.medicineId === medicineId
  );
  const effectiveAt = effectiveAtIso ?? new Date().toISOString();
  if (existing) {
    existing.tabletPrice = newTabletPrice;
    existing.effectiveAt = effectiveAt;
  } else {
    next.headOffice.regionalPrices.push({
      regionCode,
      medicineId,
      tabletPrice: newTabletPrice,
      effectiveAt,
    });
  }
  return next;
}

export function dispatchTransfer(
  world: PharmaSyncWorld,
  sourceBranchId: string,
  destinationBranchId: string,
  batchNumber: string,
  quantityUnits: number
): PharmaSyncWorld {
  if (sourceBranchId === destinationBranchId) {
    throw new Error('Source and destination branches must differ.');
  }
  if (quantityUnits <= 0) {
    throw new Error('Transfer quantity must be positive.');
  }
  const next = structuredClone(world);
  const srcBranch = next.branches[sourceBranchId];
  const srcBatch = srcBranch.batches.find((b) => b.batchNumber === batchNumber);
  if (!srcBatch || srcBatch.status !== 'ACTIVE' || srcBatch.quantityUnits < quantityUnits) {
    throw new Error('Insufficient active stock in source batch for transfer.');
  }
  srcBatch.quantityUnits -= quantityUnits;

  const transfer: StockTransfer = {
    transferId: nextUuid('TRF').toUpperCase(),
    sourceBranchId,
    destinationBranchId,
    medicineId: srcBatch.medicineId,
    batchNumber,
    dispatchedQuantityUnits: quantityUnits,
    status: 'DISPATCHED',
    dispatchedAt: new Date().toISOString(),
  };

  srcBranch.movements.push({
    branchId: sourceBranchId,
    medicineId: srcBatch.medicineId,
    batchNumber,
    movementType: 'TRANSFER_OUT',
    signedDeltaUnits: -quantityUnits,
    referenceId: transfer.transferId,
    occurredAt: transfer.dispatchedAt,
  });

  const seq = srcBranch.nextSequenceNumber;
  srcBranch.nextSequenceNumber += 1;
  srcBranch.outbox.push({
    operationId: nextUuid('op'),
    branchId: sourceBranchId,
    operationType: 'STOCK_TRANSFERRED',
    sequenceNumber: seq,
    createdAt: transfer.dispatchedAt,
    syncStatus: 'PENDING',
    payload: transfer,
  });

  next.headOffice.transfers.unshift(transfer);
  next.headOffice.branchLastSync[sourceBranchId].pendingCount = srcBranch.outbox.filter(
    (o) => o.syncStatus === 'PENDING'
  ).length;
  return next;
}

export function confirmTransferReceipt(
  world: PharmaSyncWorld,
  transferId: string,
  receivedQuantityUnits: number
): PharmaSyncWorld {
  const next = structuredClone(world);
  const transfer = next.headOffice.transfers.find((t) => t.transferId === transferId);
  if (!transfer || transfer.status === 'RECEIVED') {
    throw new Error('Transfer not found or already received.');
  }

  const now = new Date().toISOString();
  transfer.receivedQuantityUnits = receivedQuantityUnits;
  transfer.receivedAt = now;
  transfer.status = 'RECEIVED';

  if (receivedQuantityUnits !== transfer.dispatchedQuantityUnits) {
    transfer.discrepancyNote = `Discrepancy: dispatched ${transfer.dispatchedQuantityUnits}, received ${receivedQuantityUnits}`;
    next.headOffice.conflicts.unshift({
      conflictId: nextUuid('CNF'),
      branchId: transfer.destinationBranchId,
      conflictType: 'TRANSFER_DISCREPANCY',
      medicineId: transfer.medicineId,
      batchNumber: transfer.batchNumber,
      referenceReceipt: transfer.transferId,
      affectedUnits: Math.abs(transfer.dispatchedQuantityUnits - receivedQuantityUnits),
      financialDifference: 0,
      description: transfer.discrepancyNote,
      resolved: false,
      detectedAt: now,
    });
  }

  const destBranch = next.branches[transfer.destinationBranchId];
  let destBatch = destBranch.batches.find((b) => b.batchNumber === transfer.batchNumber);
  if (!destBatch) {
    destBatch = {
      batchNumber: transfer.batchNumber,
      medicineId: transfer.medicineId,
      branchId: transfer.destinationBranchId,
      expiryDate: '2027-06-01',
      quantityUnits: 0,
      purchasePrice: 1,
      sellingPrice: destBranch.localPrices[transfer.medicineId] ?? 1,
      status: 'ACTIVE',
    };
    destBranch.batches.push(destBatch);
  }
  destBatch.quantityUnits += receivedQuantityUnits;
  destBranch.movements.push({
    branchId: transfer.destinationBranchId,
    medicineId: transfer.medicineId,
    batchNumber: transfer.batchNumber,
    movementType: 'TRANSFER_IN',
    signedDeltaUnits: receivedQuantityUnits,
    referenceId: transfer.transferId,
    occurredAt: now,
  });

  // Update central destination batch
  const centralDest = next.headOffice.centralBatches.find(
    (b) => b.branchId === transfer.destinationBranchId && b.batchNumber === transfer.batchNumber
  );
  if (centralDest) {
    centralDest.quantityUnits += receivedQuantityUnits;
  }

  return next;
}

export function syncBranchToHeadOffice(
  world: PharmaSyncWorld,
  branchId: string,
  maxEventsPerCall = Infinity
): { world: PharmaSyncWorld; ackedCount: number; duplicatesSkipped: number; pulledUpdates: number } {
  const next = structuredClone(world);
  const branch = next.branches[branchId];
  if (!branch) throw new Error(`Unknown branch ${branchId}`);
  if (branch.isOffline) {
    throw new Error(`Branch ${branchId} is offline. Reconnect before synchronizing.`);
  }

  const pending = branch.outbox
    .filter((o) => o.syncStatus === 'PENDING')
    .sort((a, b) => a.sequenceNumber - b.sequenceNumber)
    .slice(0, maxEventsPerCall);

  let ackedCount = 0;
  let duplicatesSkipped = 0;
  const ackSet = new Set(next.headOffice.acknowledgedOperationIds);

  for (const op of pending) {
    if (ackSet.has(op.operationId)) {
      op.syncStatus = 'ACKNOWLEDGED';
      duplicatesSkipped += 1;
      continue;
    }

    if (op.operationType === 'SALE_CREATED') {
      const sale = op.payload as SaleRecord;
      next.headOffice.centralSales.unshift(sale);

      for (const item of sale.items) {
        const centralBatch = next.headOffice.centralBatches.find(
          (b) => b.branchId === branchId && b.batchNumber === item.batchNumber
        );
        if (centralBatch) {
          centralBatch.quantityUnits -= item.baseUnitsDeducted;
          next.headOffice.centralMovements.push({
            branchId,
            medicineId: item.medicineId,
            batchNumber: item.batchNumber,
            movementType: 'SALE',
            signedDeltaUnits: -item.baseUnitsDeducted,
            referenceId: sale.receiptNumber,
            occurredAt: sale.soldAt,
          });

          if (centralBatch.quantityUnits < 0) {
            next.headOffice.stockCountTasks.unshift({
              taskId: nextUuid('TSK'),
              branchId,
              medicineId: item.medicineId,
              batchNumber: item.batchNumber,
              negativeStockUnits: centralBatch.quantityUnits,
              reason: `Negative stock (${centralBatch.quantityUnits}) after sync; physical count required.`,
              status: 'OPEN',
              createdAt: new Date().toISOString(),
            });
            next.headOffice.conflicts.unshift({
              conflictId: nextUuid('CNF'),
              branchId,
              conflictType: 'NEGATIVE_STOCK',
              medicineId: item.medicineId,
              batchNumber: item.batchNumber,
              referenceReceipt: sale.receiptNumber,
              affectedUnits: Math.abs(centralBatch.quantityUnits),
              financialDifference: 0,
              description: `Negative stock (${centralBatch.quantityUnits}) flagged without silent overwrite.`,
              resolved: false,
              detectedAt: new Date().toISOString(),
            });
          }
        }

        // Conflict 1: Old Price Sale
        const regPrice = next.headOffice.regionalPrices.find(
          (p) => p.regionCode === branch.regionCode && p.medicineId === item.medicineId
        );
        if (regPrice && regPrice.effectiveAt < sale.soldAt && regPrice.tabletPrice !== item.unitPrice) {
          const diff = Number(((regPrice.tabletPrice - item.unitPrice) * item.baseUnitsDeducted).toFixed(2));
          next.headOffice.conflicts.unshift({
            conflictId: nextUuid('CNF'),
            branchId,
            conflictType: 'OLD_PRICE_SALE',
            medicineId: item.medicineId,
            batchNumber: item.batchNumber,
            referenceReceipt: sale.receiptNumber,
            affectedUnits: item.baseUnitsDeducted,
            financialDifference: diff,
            description: `Offline sale preserved at BDT ${item.unitPrice.toFixed(2)} (central price BDT ${regPrice.tabletPrice.toFixed(2)}).`,
            resolved: false,
            detectedAt: new Date().toISOString(),
          });
        }

        // Conflict 3: Offline Recall Sale
        const recall = next.headOffice.recalls.find((r) => r.batchNumber === item.batchNumber);
        if (recall && sale.soldAt > recall.recalledAt) {
          next.headOffice.conflicts.unshift({
            conflictId: nextUuid('CNF'),
            branchId,
            conflictType: 'OFFLINE_RECALL_SALE',
            medicineId: item.medicineId,
            batchNumber: item.batchNumber,
            referenceReceipt: sale.receiptNumber,
            affectedUnits: item.baseUnitsDeducted,
            financialDifference: item.lineTotal,
            description: `Offline sale occurred after central recall (${recall.reason}).`,
            resolved: false,
            detectedAt: new Date().toISOString(),
          });
        }
      }
    } else if (op.operationType === 'STOCK_TRANSFERRED') {
      const trf = op.payload as StockTransfer;
      const centralSrc = next.headOffice.centralBatches.find(
        (b) => b.branchId === trf.sourceBranchId && b.batchNumber === trf.batchNumber
      );
      if (centralSrc) {
        centralSrc.quantityUnits -= trf.dispatchedQuantityUnits;
      }
    }

    ackSet.add(op.operationId);
    next.headOffice.acknowledgedOperationIds.push(op.operationId);
    op.syncStatus = 'ACKNOWLEDGED';
    branch.lastAckSequenceNumber = Math.max(branch.lastAckSequenceNumber, op.sequenceNumber);
    ackedCount += 1;
  }

  // Pull Head Office price updates and recalls down to branch
  let pulledUpdates = 0;
  for (const rp of next.headOffice.regionalPrices) {
    if (rp.regionCode === branch.regionCode && branch.localPrices[rp.medicineId] !== rp.tabletPrice) {
      branch.localPrices[rp.medicineId] = rp.tabletPrice;
      for (const b of branch.batches) {
        if (b.medicineId === rp.medicineId) b.sellingPrice = rp.tabletPrice;
      }
      pulledUpdates += 1;
    }
  }

  for (const recall of next.headOffice.recalls) {
    if (!branch.recallsReceived.some((r) => r.recallId === recall.recallId)) {
      branch.recallsReceived.unshift(recall);
      for (const b of branch.batches) {
        if (b.batchNumber === recall.batchNumber) {
          b.status = 'RECALLED';
        }
      }
      pulledUpdates += 1;
    }
  }

  const now = new Date().toISOString();
  branch.lastSyncAt = now;
  next.headOffice.branchLastSync[branchId] = {
    lastSyncAt: now,
    lastAckSeq: branch.lastAckSequenceNumber,
    pendingCount: branch.outbox.filter((o) => o.syncStatus === 'PENDING').length,
  };

  return { world: next, ackedCount, duplicatesSkipped, pulledUpdates };
}
