import test from 'node:test';
import assert from 'node:assert/strict';
import {
  calculateReorderPoint,
  confirmTransferReceipt,
  createInitialWorld,
  dispatchTransfer,
  issueCentralRecall,
  pickFefoBatches,
  processBranchSale,
  syncBranchToHeadOffice,
  toBaseTablets,
  unitPriceForLevel,
  updateRegionalPrice,
  verifyReconciliationEquation,
} from './pharmasyncEngine';

test('Box -> Strip -> Tablet unit conversion calculates base tablets and prices', () => {
  assert.equal(toBaseTablets(1, 'BOX', 10, 10), 100);
  assert.equal(toBaseTablets(2, 'STRIP', 10, 10), 20);
  assert.equal(toBaseTablets(5, 'TABLET', 10, 10), 5);
  assert.equal(unitPriceForLevel(1.2, 'BOX', 10, 10), 120);
});

test('FEFO picks earliest-expiring active batch and skips expired and recalled batches', () => {
  const world = createInitialWorld('2026-11-26');
  const br1 = world.branches['BR-01'];
  const picks = pickFefoBatches(br1.batches, 'MED-001', 350, '2026-11-26');

  assert.equal(picks.length, 2);
  assert.equal(picks[0].batch.batchNumber, 'B-NAPA-01');
  assert.equal(picks[0].unitsPicked, 300);
  assert.equal(picks[1].batch.batchNumber, 'B-NAPA-02');
  assert.equal(picks[1].unitsPicked, 50);
  assert.ok(!picks.some((p) => p.batch.batchNumber === 'B-NAPA-EXP'));
});

test('Prescription-only medicine sale fails without prescription and succeeds with valid prescription', () => {
  const world = createInitialWorld('2026-11-26');
  assert.throws(
    () =>
      processBranchSale(
        world,
        'BR-01',
        [{ medicineId: 'MED-002', unitLevel: 'TABLET', quantity: 2 }],
        undefined,
        '2026-11-26'
      ),
    /Prescription-only medicine requires/
  );

  const res = processBranchSale(
    world,
    'BR-01',
    [{ medicineId: 'MED-002', unitLevel: 'STRIP', quantity: 1 }],
    { prescriberRegNo: 'BMDC-45210', patientName: 'Rahim Uddin', prescriptionDate: '2026-11-26' },
    '2026-11-26'
  );
  assert.equal(res.sale.items[0].baseUnitsDeducted, 6);
  assert.equal(res.world.branches['BR-01'].outbox.length, 1);
});

test('Offline Old Price Sale & Offline Recall Sale trigger deterministic conflicts on sync and block recalled batch', () => {
  let world = createInitialWorld('2026-11-26');
  world.branches['BR-01'].isOffline = true;

  // Head office updates Napa price and recalls B-NAPA-01 while BR-01 is offline
  world = updateRegionalPrice(world, 'DHAKA', 'MED-001', 1.8, '2026-11-26T08:00:00Z');
  world = issueCentralRecall(world, 'B-NAPA-01', 'MED-001', 'Stability test failed', '2026-11-26T08:30:00Z');

  // Offline branch sells B-NAPA-01 at old price 1.20 after recall time
  const saleRes = processBranchSale(
    world,
    'BR-01',
    [{ medicineId: 'MED-001', unitLevel: 'TABLET', quantity: 5 }],
    undefined,
    '2026-11-26',
    '2026-11-26T09:00:00Z'
  );
  world = saleRes.world;
  assert.equal(saleRes.sale.items[0].unitPrice, 1.2);

  // Reconnect and sync
  world.branches['BR-01'].isOffline = false;
  const syncRes = syncBranchToHeadOffice(world, 'BR-01');
  world = syncRes.world;

  assert.equal(syncRes.ackedCount, 1);
  assert.ok(world.headOffice.conflicts.some((c) => c.conflictType === 'OLD_PRICE_SALE'));
  assert.ok(world.headOffice.conflicts.some((c) => c.conflictType === 'OFFLINE_RECALL_SALE'));

  // Branch batch B-NAPA-01 must now be RECALLED and blocked from future sales
  const napa1 = world.branches['BR-01'].batches.find((b) => b.batchNumber === 'B-NAPA-01');
  assert.equal(napa1?.status, 'RECALLED');
});

test('Resumable batch sync does not duplicate already acknowledged operations', () => {
  let world = createInitialWorld('2026-11-26');
  world.branches['BR-01'].isOffline = true;

  for (let i = 0; i < 4; i++) {
    world = processBranchSale(
      world,
      'BR-01',
      [{ medicineId: 'MED-001', unitLevel: 'TABLET', quantity: 1 }],
      undefined,
      '2026-11-26',
      '2026-11-26T10:00:00Z'
    ).world;
  }

  world.branches['BR-01'].isOffline = false;
  const batch1 = syncBranchToHeadOffice(world, 'BR-01', 2);
  assert.equal(batch1.ackedCount, 2);
  world = batch1.world;

  const batch2 = syncBranchToHeadOffice(world, 'BR-01', 2);
  assert.equal(batch2.ackedCount, 2);
  assert.equal(batch2.duplicatesSkipped, 0);
  assert.equal(batch2.world.headOffice.centralSales.length, 4);
});

test('Transfer discrepancy, reorder formula, and reconciliation equation hold', () => {
  let world = createInitialWorld('2026-11-26');
  world = dispatchTransfer(world, 'BR-01', 'BR-02', 'B-NAPA-02', 50);
  const trfId = world.headOffice.transfers[0].transferId;
  world = confirmTransferReceipt(world, trfId, 45);

  assert.ok(world.headOffice.conflicts.some((c) => c.conflictType === 'TRANSFER_DISCREPANCY'));

  const br1Batch = world.branches['BR-01'].batches.find((b) => b.batchNumber === 'B-NAPA-02')!;
  const br1Moves = world.branches['BR-01'].movements.filter((m) => m.batchNumber === 'B-NAPA-02');
  assert.equal(verifyReconciliationEquation(br1Batch.quantityUnits, br1Moves), true);

  const reorder = calculateReorderPoint(300, 5, 40, 60);
  assert.equal(reorder.avgDailySales, 10);
  assert.equal(reorder.reorderPointUnits, 90);
  assert.equal(reorder.suggestedOrderUnits, 30);
});
