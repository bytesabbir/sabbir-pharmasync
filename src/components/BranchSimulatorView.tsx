import React, { useState } from 'react';
import {
  PharmaSyncWorld,
  UnitLevel,
  confirmTransferReceipt,
  dispatchTransfer,
  pickFefoBatches,
  processBranchSale,
  syncBranchToHeadOffice,
  toBaseTablets,
  unitPriceForLevel,
  verifyReconciliationEquation,
} from '../domain/pharmasyncEngine';
import { Printer, RefreshCw, Search, Wifi, WifiOff } from 'lucide-react';

interface BranchSimulatorViewProps {
  world: PharmaSyncWorld;
  onUpdateWorld: (next: PharmaSyncWorld) => void;
  selectedBranchId: string;
  onSelectBranch: (id: string) => void;
  todayIso: string;
}

type BranchSubTab = 'pos' | 'inventory' | 'transfers' | 'sync';

export const BranchSimulatorView: React.FC<BranchSimulatorViewProps> = ({
  world,
  onUpdateWorld,
  selectedBranchId,
  onSelectBranch,
  todayIso,
}) => {
  const [subTab, setSubTab] = useState<BranchSubTab>('pos');
  const [searchQuery, setSearchQuery] = useState('');
  const [barcodeInput, setBarcodeInput] = useState('');
  const [selectedMedId, setSelectedMedId] = useState('MED-001');
  const [unitLevel, setUnitLevel] = useState<UnitLevel>('TABLET');
  const [quantity, setQuantity] = useState(2);
  const [prescriberRegNo, setPrescriberRegNo] = useState('');
  const [patientName, setPatientName] = useState('');
  const [prescriptionDate, setPrescriptionDate] = useState(todayIso);

  const [transferDest, setTransferDest] = useState('BR-02');
  const [transferBatch, setTransferBatch] = useState('B-NAPA-02');
  const [transferQty, setTransferQty] = useState(20);
  const [receiveQtyMap, setReceiveQtyMap] = useState<Record<string, number>>({});

  const [statusMessage, setStatusMessage] = useState<{ type: 'ok' | 'error'; text: string } | null>(null);
  const [lastReceipt, setLastReceipt] = useState<string>('');

  const branch = world.branches[selectedBranchId];
  const medicines = world.headOffice.medicines;
  const selectedMed = medicines.find((m) => m.medicineId === selectedMedId) ?? medicines[0];

  const filteredMedicines = medicines.filter(
    (m) =>
      !searchQuery.trim() ||
      m.brandName.toLowerCase().includes(searchQuery.toLowerCase()) ||
      m.genericName.toLowerCase().includes(searchQuery.toLowerCase()) ||
      m.barcode.includes(searchQuery.trim())
  );

  const pendingOutbox = branch.outbox.filter((o) => o.syncStatus === 'PENDING');
  const activeSafeUnits = branch.batches
    .filter((b) => b.status === 'ACTIVE' && b.expiryDate >= todayIso)
    .reduce((sum, b) => sum + b.quantityUnits, 0);
  const expiring90Count = branch.batches.filter((b) => {
    const exp = new Date(`${b.expiryDate}T00:00:00Z`).getTime();
    const now = new Date(`${todayIso}T00:00:00Z`).getTime();
    const diffDays = (exp - now) / (1000 * 60 * 60 * 24);
    return diffDays >= 0 && diffDays <= 90 && b.status === 'ACTIVE';
  }).length;

  let fefoPreview = '';
  try {
    const reqUnits = toBaseTablets(
      Math.max(1, quantity),
      unitLevel,
      selectedMed.stripsPerBox,
      selectedMed.tabletsPerStrip
    );
    const picks = pickFefoBatches(branch.batches, selectedMed.medicineId, reqUnits, todayIso);
    fefoPreview = picks.map((p) => `${p.batch.batchNumber} (exp ${p.batch.expiryDate}, -${p.unitsPicked}u)`).join(' + ');
  } catch (err) {
    fefoPreview = err instanceof Error ? err.message : 'No safe stock';
  }

  const handleBarcodeLookup = (e: React.FormEvent) => {
    e.preventDefault();
    const found = medicines.find((m) => m.barcode === barcodeInput.trim());
    if (!found) {
      setStatusMessage({ type: 'error', text: `No medicine found for barcode "${barcodeInput.trim()}".` });
      return;
    }
    setSelectedMedId(found.medicineId);
    setStatusMessage({
      type: 'ok',
      text: `Scanned ${found.brandName} ${found.strength} (${found.genericName}) · ${found.prescriptionOnly ? 'Rx Required' : 'OTC'}.`,
    });
  };

  const handleToggleOffline = () => {
    const next = structuredClone(world);
    next.branches[selectedBranchId].isOffline = !branch.isOffline;
    onUpdateWorld(next);
    setStatusMessage({
      type: 'ok',
      text: next.branches[selectedBranchId].isOffline
        ? `${selectedBranchId} switched to OFFLINE mode. Sales continue locally in H2 + Outbox.`
        : `${selectedBranchId} reconnected (ONLINE). Ready to synchronize ${pendingOutbox.length} queued operations.`,
    });
  };

  const handleCheckout = (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const rx =
        selectedMed.prescriptionOnly || prescriberRegNo.trim()
          ? {
              prescriberRegNo: prescriberRegNo.trim(),
              patientName: patientName.trim(),
              prescriptionDate,
            }
          : undefined;
      const result = processBranchSale(
        world,
        selectedBranchId,
        [{ medicineId: selectedMed.medicineId, unitLevel, quantity }],
        rx,
        todayIso
      );
      onUpdateWorld(result.world);
      setLastReceipt(result.receiptText);
      setStatusMessage({
        type: 'ok',
        text: `Sale completed (${result.sale.receiptNumber}) · BDT ${result.sale.totalAmount.toFixed(2)} · Saved locally & queued in Outbox.`,
      });
    } catch (err) {
      setStatusMessage({
        type: 'error',
        text: err instanceof Error ? err.message : 'Checkout failed.',
      });
    }
  };

  const handleSync = (maxBatch?: number) => {
    try {
      const res = syncBranchToHeadOffice(world, selectedBranchId, maxBatch ?? Infinity);
      onUpdateWorld(res.world);
      setStatusMessage({
        type: 'ok',
        text: `Synced ${res.ackedCount} operation(s), skipped ${res.duplicatesSkipped} duplicate(s), pulled ${res.pulledUpdates} Head Office update(s).`,
      });
    } catch (err) {
      setStatusMessage({
        type: 'error',
        text: err instanceof Error ? err.message : 'Sync failed.',
      });
    }
  };

  const handleDispatchTransfer = (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const next = dispatchTransfer(world, selectedBranchId, transferDest, transferBatch, transferQty);
      onUpdateWorld(next);
      setStatusMessage({
        type: 'ok',
        text: `Dispatched ${transferQty} units of ${transferBatch} from ${selectedBranchId} to ${transferDest}.`,
      });
    } catch (err) {
      setStatusMessage({
        type: 'error',
        text: err instanceof Error ? err.message : 'Transfer dispatch failed.',
      });
    }
  };

  const handleConfirmReceive = (transferId: string) => {
    try {
      const trf = world.headOffice.transfers.find((t) => t.transferId === transferId);
      const qty = receiveQtyMap[transferId] ?? trf?.dispatchedQuantityUnits ?? 0;
      const next = confirmTransferReceipt(world, transferId, qty);
      onUpdateWorld(next);
      setStatusMessage({
        type: 'ok',
        text: `Transfer ${transferId} confirmed (${qty} units received).`,
      });
    } catch (err) {
      setStatusMessage({
        type: 'error',
        text: err instanceof Error ? err.message : 'Transfer confirmation failed.',
      });
    }
  };

  const currentTabletPrice = branch.localPrices[selectedMed.medicineId] ?? selectedMed.baseTabletPrice;
  const activeUnitPrice = unitPriceForLevel(
    currentTabletPrice,
    unitLevel,
    selectedMed.stripsPerBox,
    selectedMed.tabletsPerStrip
  );

  return (
    <div className="space-y-6">
      {/* Branch Control Bar */}
      <section className="bg-white border border-slate-200 rounded-lg px-5 py-4 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
        <div className="flex flex-wrap items-center gap-4 min-w-0">
          <div>
            <label htmlFor="branchSelector" className="block text-xs font-medium text-slate-500 mb-1">
              Active Branch Terminal
            </label>
            <select
              id="branchSelector"
              value={selectedBranchId}
              onChange={(e) => {
                onSelectBranch(e.target.value);
                setStatusMessage(null);
              }}
              className="border border-slate-300 rounded-md px-3 py-1.5 text-sm font-medium text-slate-900 bg-white focus:outline-none focus:ring-2 focus:ring-emerald-700"
            >
              {Object.values(world.branches).map((b) => (
                <option key={b.branchId} value={b.branchId}>
                  {b.branchId} — {b.name} ({b.regionCode})
                </option>
              ))}
            </select>
          </div>
          <div className="text-xs text-slate-600 flex flex-wrap items-center gap-2 lg:pt-5">
            <span className={branch.isOffline ? 'font-semibold text-amber-700' : 'font-semibold text-emerald-700'}>
              {branch.isOffline ? 'Link: OFFLINE (Local H2 Mode)' : 'Link: ONLINE'}
            </span>
            <span aria-hidden="true">·</span>
            <span className="font-mono-num">Pending Outbox: {pendingOutbox.length}</span>
            <span aria-hidden="true">·</span>
            <span className="font-mono-num">Safe Stock: {activeSafeUnits} units</span>
            <span aria-hidden="true">·</span>
            <span className="font-mono-num">Expiring ≤90d: {expiring90Count} batches</span>
          </div>
        </div>

        <div className="flex items-center gap-2.5 shrink-0 lg:pt-4">
          <button
            type="button"
            onClick={handleToggleOffline}
            className="inline-flex items-center gap-2 px-3.5 py-2 text-xs font-semibold rounded-md border border-slate-300 bg-white text-slate-800 hover:bg-slate-50 transition-colors whitespace-nowrap shrink-0"
          >
            {branch.isOffline ? <Wifi className="w-4 h-4 text-emerald-700" /> : <WifiOff className="w-4 h-4 text-amber-700" />}
            {branch.isOffline ? 'Reconnect Branch' : 'Simulate Offline'}
          </button>
          <button
            type="button"
            onClick={() => handleSync()}
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800 transition-colors whitespace-nowrap shrink-0"
          >
            <RefreshCw className="w-4 h-4" />
            Sync Now
          </button>
        </div>
      </section>

      {statusMessage && (
        <div
          role="status"
          className={`rounded-md border px-4 py-3 text-sm font-medium ${
            statusMessage.type === 'ok'
              ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
              : 'bg-red-50 border-red-200 text-red-900'
          }`}
        >
          {statusMessage.text}
        </div>
      )}

      {/* Sub-navigation */}
      <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-lg w-fit">
        {(
          [
            ['pos', 'POS & Checkout'],
            ['inventory', 'Batches & Expiry'],
            ['transfers', 'Stock Transfers'],
            ['sync', `Outbox Queue (${pendingOutbox.length})`],
          ] as Array<[BranchSubTab, string]>
        ).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setSubTab(key)}
            className={`px-3.5 py-1.5 text-xs font-semibold rounded-md transition-colors whitespace-nowrap shrink-0 ${
              subTab === key ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {subTab === 'pos' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Left: Search & Checkout Form */}
          <div className="lg:col-span-7 bg-white border border-slate-200 rounded-lg p-6 space-y-6">
            <div className="flex flex-wrap items-end justify-between gap-4 border-b border-slate-100 pb-5">
              <form onSubmit={handleBarcodeLookup} className="flex items-end gap-2 flex-1 min-w-[260px]">
                <div className="flex-1">
                  <label htmlFor="barcodeInput" className="block text-xs font-semibold text-slate-600 mb-1">
                    Barcode Scanner Lookup (Mock Adapter)
                  </label>
                  <input
                    id="barcodeInput"
                    type="text"
                    value={barcodeInput}
                    onChange={(e) => setBarcodeInput(e.target.value)}
                    placeholder="8901001001 (Napa) or 8901001002 (Zimax Rx)"
                    className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm font-mono-num"
                  />
                </div>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold rounded-md border border-slate-300 bg-white text-slate-800 hover:bg-slate-50 whitespace-nowrap shrink-0"
                >
                  Scan Barcode
                </button>
              </form>

              <div className="min-w-[200px]">
                <label htmlFor="medSearch" className="block text-xs font-semibold text-slate-600 mb-1">
                  Filter Catalogue
                </label>
                <div className="relative">
                  <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
                  <input
                    id="medSearch"
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Generic or brand..."
                    className="w-full border border-slate-300 rounded-md pl-9 pr-3 py-2 text-sm"
                  />
                </div>
              </div>
            </div>

            <form onSubmit={handleCheckout} className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="md:col-span-2">
                  <label htmlFor="medicineSelect" className="block text-xs font-semibold text-slate-600 mb-1">
                    Medicine
                  </label>
                  <select
                    id="medicineSelect"
                    value={selectedMedId}
                    onChange={(e) => setSelectedMedId(e.target.value)}
                    className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
                  >
                    {filteredMedicines.map((m) => (
                      <option key={m.medicineId} value={m.medicineId}>
                        {m.brandName} {m.strength} ({m.genericName}) — {m.prescriptionOnly ? 'Rx Only' : 'OTC'}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="unitSelect" className="block text-xs font-semibold text-slate-600 mb-1">
                    Pack Unit
                  </label>
                  <select
                    id="unitSelect"
                    value={unitLevel}
                    onChange={(e) => setUnitLevel(e.target.value as UnitLevel)}
                    className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
                  >
                    <option value="TABLET">Tablet (1 base)</option>
                    <option value="STRIP">Strip ({selectedMed.tabletsPerStrip} tabs)</option>
                    <option value="BOX">Box ({selectedMed.stripsPerBox * selectedMed.tabletsPerStrip} tabs)</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-end">
                <div>
                  <label htmlFor="qtyInput" className="block text-xs font-semibold text-slate-600 mb-1">
                    Quantity
                  </label>
                  <input
                    id="qtyInput"
                    type="number"
                    min={1}
                    value={quantity}
                    onChange={(e) => setQuantity(Math.max(1, Number(e.target.value)))}
                    className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm font-mono-num"
                  />
                </div>
                <div className="md:col-span-2 text-xs text-slate-600 bg-slate-50 border border-slate-200 rounded-md px-3 py-2.5">
                  <div>
                    Unit Price: <strong className="font-mono-num text-slate-900">BDT {activeUnitPrice.toFixed(2)}</strong>
                    <span className="mx-2" aria-hidden="true">·</span>
                    Line Total:{' '}
                    <strong className="font-mono-num text-emerald-700">
                      BDT {(activeUnitPrice * quantity).toFixed(2)}
                    </strong>
                  </div>
                  <div className="mt-1 text-slate-500">
                    FEFO Allocation Preview: <span className="font-mono-num text-slate-800">{fefoPreview}</span>
                  </div>
                </div>
              </div>

              {/* Prescription Section */}
              <div className="border-t border-slate-100 pt-4">
                <div className="flex items-center justify-between mb-3">
                  <h3 className="text-sm font-semibold text-slate-900">
                    Prescription Record {selectedMed.prescriptionOnly ? '(Mandatory for Rx-Only Medicine)' : '(Optional for OTC)'}
                  </h3>
                </div>
                <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                  <div>
                    <label htmlFor="rxRegNo" className="block text-xs font-semibold text-slate-600 mb-1">
                      Prescriber Reg No
                    </label>
                    <input
                      id="rxRegNo"
                      type="text"
                      value={prescriberRegNo}
                      onChange={(e) => setPrescriberRegNo(e.target.value)}
                      placeholder="BMDC-45210"
                      className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label htmlFor="rxPatient" className="block text-xs font-semibold text-slate-600 mb-1">
                      Patient Name
                    </label>
                    <input
                      id="rxPatient"
                      type="text"
                      value={patientName}
                      onChange={(e) => setPatientName(e.target.value)}
                      placeholder="Patient full name"
                      className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label htmlFor="rxDate" className="block text-xs font-semibold text-slate-600 mb-1">
                      Prescription Date
                    </label>
                    <input
                      id="rxDate"
                      type="date"
                      value={prescriptionDate}
                      onChange={(e) => setPrescriptionDate(e.target.value)}
                      className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm font-mono-num"
                    />
                  </div>
                </div>
              </div>

              <div className="pt-2">
                <button
                  type="submit"
                  className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800 transition-colors"
                >
                  <Printer className="w-4 h-4" />
                  Complete Sale &amp; Print Receipt
                </button>
              </div>
            </form>
          </div>

          {/* Right: Thermal Receipt & Local Sales History */}
          <div className="lg:col-span-5 space-y-6">
            <div className="bg-white border border-slate-200 rounded-lg p-5">
              <h3 className="text-sm font-semibold text-slate-900 mb-3">Mock Receipt Printer Output</h3>
              {lastReceipt ? (
                <pre className="bg-slate-50 border border-slate-200 rounded-md p-4 text-xs font-mono-num overflow-x-auto text-slate-800">
                  {lastReceipt}
                </pre>
              ) : (
                <p className="text-sm text-slate-500">Complete a checkout to generate a thermal receipt preview.</p>
              )}
            </div>

            <div className="bg-white border border-slate-200 rounded-lg p-5">
              <h3 className="text-sm font-semibold text-slate-900 mb-3">Recent Local Branch Sales ({branch.sales.length})</h3>
              {branch.sales.length === 0 ? (
                <p className="text-sm text-slate-500">No sales recorded in this branch yet.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-xs">
                    <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2 text-left font-semibold">Receipt</th>
                        <th className="py-2 text-left font-semibold">Batches</th>
                        <th className="py-2 text-right font-semibold">Total</th>
                      </tr>
                    </thead>
                    <tbody>
                      {branch.sales.slice(0, 6).map((s) => (
                        <tr key={s.saleId} className="border-b border-slate-100">
                          <td className="py-2 font-mono-num text-slate-800">{s.receiptNumber}</td>
                          <td className="py-2 font-mono-num text-slate-600">
                            {s.items.map((i) => `${i.batchNumber} (-${i.baseUnitsDeducted})`).join(', ')}
                          </td>
                          <td className="py-2 text-right font-mono-num font-semibold text-slate-900">
                            BDT {s.totalAmount.toFixed(2)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {subTab === 'inventory' && (
        <div className="bg-white border border-slate-200 rounded-lg p-6">
          <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
            <h3 className="text-base font-semibold text-slate-900">
              Batch Inventory — Sorted by Expiry (FEFO)
            </h3>
            <span className="text-xs text-slate-500">
              Expired and Recalled batches are automatically blocked by State Pattern
            </span>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs text-slate-500 uppercase">
                  <th className="py-2.5 text-left font-semibold">Batch</th>
                  <th className="py-2.5 text-left font-semibold">Medicine</th>
                  <th className="py-2.5 text-left font-semibold">Expiry Date</th>
                  <th className="py-2.5 text-right font-semibold">Available Units</th>
                  <th className="py-2.5 text-right font-semibold">Unit Price</th>
                  <th className="py-2.5 text-left font-semibold pl-4">Status</th>
                  <th className="py-2.5 text-left font-semibold">Reconciliation</th>
                </tr>
              </thead>
              <tbody>
                {[...branch.batches]
                  .sort((a, b) => a.expiryDate.localeCompare(b.expiryDate))
                  .map((b) => {
                    const med = medicines.find((m) => m.medicineId === b.medicineId);
                    const moves = branch.movements.filter((m) => m.batchNumber === b.batchNumber);
                    const ok = verifyReconciliationEquation(b.quantityUnits, moves);
                    return (
                      <tr key={b.batchNumber} className="border-b border-slate-100 hover:bg-slate-50">
                        <td className="py-2.5 font-mono-num font-medium text-slate-900">{b.batchNumber}</td>
                        <td className="py-2.5 text-slate-700">
                          {med ? `${med.brandName} ${med.strength}` : b.medicineId}
                        </td>
                        <td className="py-2.5 font-mono-num text-slate-700">{b.expiryDate}</td>
                        <td className="py-2.5 text-right font-mono-num font-semibold text-slate-900">
                          {b.quantityUnits}
                        </td>
                        <td className="py-2.5 text-right font-mono-num text-slate-700">
                          BDT {b.sellingPrice.toFixed(2)}
                        </td>
                        <td className="py-2.5 pl-4 text-xs font-semibold">
                          <span
                            className={
                              b.status === 'ACTIVE'
                                ? 'text-emerald-700'
                                : b.status === 'EXPIRED' || b.status === 'RECALLED'
                                ? 'text-red-700'
                                : 'text-amber-700'
                            }
                          >
                            {b.status}
                          </span>
                        </td>
                        <td className="py-2.5 text-xs font-medium text-slate-600">
                          {ok ? 'Balanced' : 'Mismatch'}
                        </td>
                      </tr>
                    );
                  })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {subTab === 'transfers' && (
        <div className="space-y-6">
          <div className="bg-white border border-slate-200 rounded-lg p-6">
            <h3 className="text-base font-semibold text-slate-900 mb-4">Dispatch Branch-to-Branch Transfer (FR6)</h3>
            <form onSubmit={handleDispatchTransfer} className="grid grid-cols-1 md:grid-cols-4 gap-4 items-end">
              <div>
                <label htmlFor="trfDest" className="block text-xs font-semibold text-slate-600 mb-1">
                  Destination Branch
                </label>
                <select
                  id="trfDest"
                  value={transferDest}
                  onChange={(e) => setTransferDest(e.target.value)}
                  className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
                >
                  {Object.values(world.branches)
                    .filter((b) => b.branchId !== selectedBranchId)
                    .map((b) => (
                      <option key={b.branchId} value={b.branchId}>
                        {b.branchId} — {b.name}
                      </option>
                    ))}
                </select>
              </div>
              <div>
                <label htmlFor="trfBatch" className="block text-xs font-semibold text-slate-600 mb-1">
                  Source Batch
                </label>
                <select
                  id="trfBatch"
                  value={transferBatch}
                  onChange={(e) => setTransferBatch(e.target.value)}
                  className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
                >
                  {branch.batches
                    .filter((b) => b.status === 'ACTIVE' && b.quantityUnits > 0)
                    .map((b) => (
                      <option key={b.batchNumber} value={b.batchNumber}>
                        {b.batchNumber} ({b.quantityUnits} units)
                      </option>
                    ))}
                </select>
              </div>
              <div>
                <label htmlFor="trfQty" className="block text-xs font-semibold text-slate-600 mb-1">
                  Dispatch Quantity
                </label>
                <input
                  id="trfQty"
                  type="number"
                  min={1}
                  value={transferQty}
                  onChange={(e) => setTransferQty(Math.max(1, Number(e.target.value)))}
                  className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm font-mono-num"
                />
              </div>
              <button
                type="submit"
                className="px-4 py-2 text-sm font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800"
              >
                Dispatch Transfer
              </button>
            </form>
          </div>

          <div className="bg-white border border-slate-200 rounded-lg p-6">
            <h3 className="text-base font-semibold text-slate-900 mb-4">Active &amp; Completed Transfers</h3>
            {world.headOffice.transfers.length === 0 ? (
              <p className="text-sm text-slate-500">No branch transfers dispatched yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs text-slate-500 uppercase">
                      <th className="py-2 text-left">ID</th>
                      <th className="py-2 text-left">Route</th>
                      <th className="py-2 text-left">Batch</th>
                      <th className="py-2 text-right">Dispatched</th>
                      <th className="py-2 text-right">Received</th>
                      <th className="py-2 text-left pl-4">Status</th>
                      <th className="py-2 text-left">Confirm Receipt</th>
                    </tr>
                  </thead>
                  <tbody>
                    {world.headOffice.transfers.map((t) => (
                      <tr key={t.transferId} className="border-b border-slate-100">
                        <td className="py-2 font-mono-num text-xs">{t.transferId}</td>
                        <td className="py-2 font-mono-num">{t.sourceBranchId} → {t.destinationBranchId}</td>
                        <td className="py-2 font-mono-num">{t.batchNumber}</td>
                        <td className="py-2 text-right font-mono-num">{t.dispatchedQuantityUnits}</td>
                        <td className="py-2 text-right font-mono-num">{t.receivedQuantityUnits ?? '—'}</td>
                        <td className="py-2 pl-4 text-xs font-semibold">{t.status}</td>
                        <td className="py-2">
                          {t.status !== 'RECEIVED' ? (
                            <div className="flex items-center gap-2">
                              <input
                                type="number"
                                aria-label={`Received quantity for ${t.transferId}`}
                                min={0}
                                value={receiveQtyMap[t.transferId] ?? t.dispatchedQuantityUnits}
                                onChange={(e) =>
                                  setReceiveQtyMap((prev) => ({
                                    ...prev,
                                    [t.transferId]: Number(e.target.value),
                                  }))
                                }
                                className="w-20 border border-slate-300 rounded px-2 py-1 text-xs font-mono-num"
                              />
                              <button
                                type="button"
                                onClick={() => handleConfirmReceive(t.transferId)}
                                className="px-3 py-1 text-xs font-semibold rounded border border-slate-300 bg-white hover:bg-slate-50"
                              >
                                Confirm
                              </button>
                            </div>
                          ) : (
                            <span className="text-xs text-slate-600">{t.discrepancyNote ?? 'Matched'}</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {subTab === 'sync' && (
        <div className="bg-white border border-slate-200 rounded-lg p-6 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h3 className="text-base font-semibold text-slate-900">Transactional Outbox Queue</h3>
              <p className="text-xs text-slate-500 mt-1">
                Last Ack Seq: <span className="font-mono-num font-semibold">{branch.lastAckSequenceNumber}</span>
                <span className="mx-2" aria-hidden="true">·</span>
                Last Sync: <span className="font-mono-num">{branch.lastSyncAt ?? 'Never'}</span>
              </p>
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => handleSync(1)}
                className="px-3 py-1.5 text-xs font-semibold rounded-md border border-slate-300 bg-white text-slate-700 hover:bg-slate-50"
              >
                Test Halfway Sync (1 Op Batch)
              </button>
              <button
                type="button"
                onClick={() => handleSync()}
                className="px-3 py-1.5 text-xs font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800"
              >
                Sync All Pending
              </button>
            </div>
          </div>

          {branch.outbox.length === 0 ? (
            <p className="text-sm text-slate-500">Outbox is empty. Perform a sale or stock transfer to generate operations.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-xs">
                <thead>
                  <tr className="border-b border-slate-200 text-slate-500 uppercase">
                    <th className="py-2 text-left">Seq</th>
                    <th className="py-2 text-left">Operation UUID</th>
                    <th className="py-2 text-left">Type</th>
                    <th className="py-2 text-left">Created At</th>
                    <th className="py-2 text-left">Sync Status</th>
                  </tr>
                </thead>
                <tbody>
                  {[...branch.outbox].reverse().map((op) => (
                    <tr key={op.operationId} className="border-b border-slate-100">
                      <td className="py-2 font-mono-num">{op.sequenceNumber}</td>
                      <td className="py-2 font-mono-num text-slate-700">{op.operationId}</td>
                      <td className="py-2 font-semibold">{op.operationType}</td>
                      <td className="py-2 font-mono-num text-slate-600">{op.createdAt}</td>
                      <td className="py-2 font-semibold">
                        <span className={op.syncStatus === 'ACKNOWLEDGED' ? 'text-emerald-700' : 'text-amber-700'}>
                          {op.syncStatus}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
