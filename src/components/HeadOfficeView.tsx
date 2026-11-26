import React, { useState } from 'react';
import {
  PharmaSyncWorld,
  calculateReorderPoint,
  issueCentralRecall,
  updateRegionalPrice,
} from '../domain/pharmasyncEngine';
import { AlertTriangle, ShieldAlert } from 'lucide-react';

interface HeadOfficeViewProps {
  world: PharmaSyncWorld;
  onUpdateWorld: (next: PharmaSyncWorld) => void;
  todayIso: string;
}

export const HeadOfficeView: React.FC<HeadOfficeViewProps> = ({
  world,
  onUpdateWorld,
  todayIso,
}) => {
  const [filterBranch, setFilterBranch] = useState('');
  const [filterMedicine, setFilterMedicine] = useState('');
  const [recallBatch, setRecallBatch] = useState('B-NAPA-01');
  const [recallReason, setRecallReason] = useState('Manufacturer stability advisory');
  const [priceRegion, setPriceRegion] = useState('DHAKA');
  const [priceMedId, setPriceMedId] = useState('MED-001');
  const [newPrice, setNewPrice] = useState('1.80');
  const [hoNotice, setHoNotice] = useState<string | null>(null);

  const ho = world.headOffice;
  const totalStockValue = ho.centralBatches
    .filter((b) => b.status === 'ACTIVE' && b.quantityUnits > 0)
    .reduce((sum, b) => sum + b.quantityUnits * b.sellingPrice, 0);

  const expiringBatches = ho.centralBatches.filter((b) => {
    const exp = new Date(`${b.expiryDate}T00:00:00Z`).getTime();
    const now = new Date(`${todayIso}T00:00:00Z`).getTime();
    const diffDays = (exp - now) / (1000 * 60 * 60 * 24);
    return diffDays >= 0 && diffDays <= 90;
  });

  const openConflicts = ho.conflicts.filter((c) => !c.resolved);

  const filteredBatches = ho.centralBatches.filter(
    (b) =>
      (!filterBranch || b.branchId === filterBranch) &&
      (!filterMedicine || b.medicineId === filterMedicine)
  );

  const handleIssueRecall = (e: React.FormEvent) => {
    e.preventDefault();
    const match = ho.centralBatches.find((b) => b.batchNumber === recallBatch);
    const medId = match?.medicineId ?? 'MED-001';
    const next = issueCentralRecall(world, recallBatch, medId, recallReason);
    onUpdateWorld(next);
    setHoNotice(
      `Central recall issued for ${recallBatch}. Branches currently offline will block it on their next sync, and any offline sales after recall time will be flagged.`
    );
  };

  const handlePublishPrice = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = Number(newPrice);
    if (Number.isNaN(parsed) || parsed <= 0) return;
    const next = updateRegionalPrice(world, priceRegion, priceMedId, parsed);
    onUpdateWorld(next);
    setHoNotice(
      `Published regional price BDT ${parsed.toFixed(2)} for ${priceMedId} in ${priceRegion}. Offline branches selling at old price will preserve receipts and flag price delta on sync.`
    );
  };

  const handleResolveConflict = (conflictId: string) => {
    const next = structuredClone(world);
    const rec = next.headOffice.conflicts.find((c) => c.conflictId === conflictId);
    if (rec) rec.resolved = true;
    onUpdateWorld(next);
  };

  const reorderRows = Object.values(world.branches).flatMap((br) =>
    ho.medicines.map((med) => {
      const sold30 = ho.centralSales
        .filter((s) => s.branchId === br.branchId)
        .flatMap((s) => s.items)
        .filter((i) => i.medicineId === med.medicineId)
        .reduce((sum, i) => sum + i.baseUnitsDeducted, 0);
      const avail = ho.centralBatches
        .filter(
          (b) =>
            b.branchId === br.branchId &&
            b.medicineId === med.medicineId &&
            b.status === 'ACTIVE' &&
            b.expiryDate >= todayIso
        )
        .reduce((sum, b) => sum + b.quantityUnits, 0);
      const calc = calculateReorderPoint(sold30, med.supplierLeadTimeDays, med.safetyStockUnits, avail);
      return {
        branchId: br.branchId,
        medicineId: med.medicineId,
        label: `${med.brandName} ${med.strength}`,
        sold30,
        avail,
        ...calc,
      };
    })
  );

  const rxSales = ho.centralSales.filter((s) => Boolean(s.prescription));

  return (
    <div className="space-y-6">
      {/* KPI Strip */}
      <div className="grid grid-cols-2 md:grid-cols-5 gap-4">
        <div className="bg-white border border-slate-200 rounded-lg p-4">
          <div className="text-xs font-medium text-slate-500">Branches</div>
          <div className="text-2xl font-bold font-mono-num text-slate-900 mt-1">
            {Object.keys(world.branches).length}
          </div>
        </div>
        <div className="bg-white border border-slate-200 rounded-lg p-4">
          <div className="text-xs font-medium text-slate-500">Central Medicines</div>
          <div className="text-2xl font-bold font-mono-num text-slate-900 mt-1">
            {ho.medicines.length}
          </div>
        </div>
        <div className="bg-white border border-slate-200 rounded-lg p-4">
          <div className="text-xs font-medium text-slate-500">Active Stock Value</div>
          <div className="text-2xl font-bold font-mono-num text-emerald-700 mt-1">
            BDT {totalStockValue.toFixed(0)}
          </div>
        </div>
        <div className="bg-white border border-slate-200 rounded-lg p-4">
          <div className="text-xs font-medium text-slate-500">Expiring ≤ 90 Days</div>
          <div className="text-2xl font-bold font-mono-num text-amber-700 mt-1">
            {expiringBatches.length}
          </div>
        </div>
        <div className="bg-white border border-slate-200 rounded-lg p-4">
          <div className="text-xs font-medium text-slate-500">Open Conflicts</div>
          <div className="text-2xl font-bold font-mono-num text-red-700 mt-1">
            {openConflicts.length}
          </div>
        </div>
      </div>

      {hoNotice && (
        <div role="status" className="bg-emerald-50 border border-emerald-200 text-emerald-900 rounded-md px-4 py-3 text-sm font-medium">
          {hoNotice}
        </div>
      )}

      {/* Central Governance Actions: Recall & Regional Pricing */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <form onSubmit={handleIssueRecall} className="bg-white border border-slate-200 rounded-lg p-5 space-y-4">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-4 h-4 text-red-700" />
            <h3 className="text-sm font-semibold text-slate-900">Issue Central Batch Recall (FR7)</h3>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="hoRecallBatch" className="block text-xs font-semibold text-slate-600 mb-1">
                Batch Number
              </label>
              <select
                id="hoRecallBatch"
                value={recallBatch}
                onChange={(e) => setRecallBatch(e.target.value)}
                className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
              >
                <option value="B-NAPA-01">B-NAPA-01 (Paracetamol 500mg)</option>
                <option value="B-ZIM-01">B-ZIM-01 (Azithromycin 500mg)</option>
                <option value="B-SEC-01">B-SEC-01 (Omeprazole 20mg)</option>
                <option value="B-CEF-01">B-CEF-01 (Cefixime 200mg)</option>
              </select>
            </div>
            <div>
              <label htmlFor="hoRecallReason" className="block text-xs font-semibold text-slate-600 mb-1">
                Reason
              </label>
              <input
                id="hoRecallReason"
                type="text"
                value={recallReason}
                onChange={(e) => setRecallReason(e.target.value)}
                className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm"
                required
              />
            </div>
          </div>
          <button
            type="submit"
            className="px-4 py-2 text-xs font-semibold rounded-md bg-red-700 text-white hover:bg-red-800 transition-colors"
          >
            Publish Batch Recall
          </button>
        </form>

        <form onSubmit={handlePublishPrice} className="bg-white border border-slate-200 rounded-lg p-5 space-y-4">
          <h3 className="text-sm font-semibold text-slate-900">Publish Regional Price Update (FR1 / FR5)</h3>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label htmlFor="hoRegion" className="block text-xs font-semibold text-slate-600 mb-1">
                Region
              </label>
              <select
                id="hoRegion"
                value={priceRegion}
                onChange={(e) => setPriceRegion(e.target.value)}
                className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
              >
                <option value="DHAKA">DHAKA (BR-01)</option>
                <option value="CHATTOGRAM">CHATTOGRAM (BR-02)</option>
                <option value="SYLHET">SYLHET (BR-03)</option>
              </select>
            </div>
            <div>
              <label htmlFor="hoPriceMed" className="block text-xs font-semibold text-slate-600 mb-1">
                Medicine
              </label>
              <select
                id="hoPriceMed"
                value={priceMedId}
                onChange={(e) => setPriceMedId(e.target.value)}
                className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm bg-white"
              >
                {ho.medicines.map((m) => (
                  <option key={m.medicineId} value={m.medicineId}>
                    {m.brandName} {m.strength}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="hoNewPrice" className="block text-xs font-semibold text-slate-600 mb-1">
                New Tablet Price
              </label>
              <input
                id="hoNewPrice"
                type="number"
                step="0.01"
                value={newPrice}
                onChange={(e) => setNewPrice(e.target.value)}
                className="w-full border border-slate-300 rounded-md px-3 py-2 text-sm font-mono-num"
                required
              />
            </div>
          </div>
          <button
            type="submit"
            className="px-4 py-2 text-xs font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800 transition-colors"
          >
            Update Regional Price
          </button>
        </form>
      </div>

      {/* Deterministic Conflict Resolution Report */}
      <div className="bg-white border border-slate-200 rounded-lg p-6">
        <div className="flex items-center gap-2 mb-4">
          <AlertTriangle className="w-4 h-4 text-amber-700" />
          <h3 className="text-base font-semibold text-slate-900">
            Deterministic Conflict &amp; Discrepancy Reports (FR5)
          </h3>
        </div>
        {ho.conflicts.length === 0 ? (
          <p className="text-sm text-slate-500">
            No conflicts detected yet. Try taking BR-01 offline, issuing a price update or recall centrally, selling offline, and syncing.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase">
                  <th className="py-2 text-left">Branch</th>
                  <th className="py-2 text-left">Conflict Type</th>
                  <th className="py-2 text-left">Batch / Ref</th>
                  <th className="py-2 text-right">Units</th>
                  <th className="py-2 text-right">Diff (BDT)</th>
                  <th className="py-2 text-left pl-4">Resolution Detail</th>
                  <th className="py-2 text-left">Action</th>
                </tr>
              </thead>
              <tbody>
                {ho.conflicts.map((c) => (
                  <tr key={c.conflictId} className="border-b border-slate-100">
                    <td className="py-2 font-mono-num font-semibold">{c.branchId}</td>
                    <td className="py-2 font-semibold text-red-700">{c.conflictType}</td>
                    <td className="py-2 font-mono-num">{c.batchNumber} · {c.referenceReceipt}</td>
                    <td className="py-2 text-right font-mono-num">{c.affectedUnits}</td>
                    <td className="py-2 text-right font-mono-num">{c.financialDifference.toFixed(2)}</td>
                    <td className="py-2 pl-4 text-slate-700">{c.description}</td>
                    <td className="py-2">
                      {!c.resolved ? (
                        <button
                          type="button"
                          onClick={() => handleResolveConflict(c.conflictId)}
                          className="px-2.5 py-1 text-xs font-semibold rounded border border-slate-300 bg-white hover:bg-slate-50"
                        >
                          Resolve
                        </button>
                      ) : (
                        <span className="text-emerald-700 font-semibold">Resolved</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Central Inventory Filter & Grid */}
      <div className="bg-white border border-slate-200 rounded-lg p-6">
        <div className="flex flex-wrap items-end justify-between gap-4 mb-4">
          <h3 className="text-base font-semibold text-slate-900">Central Batch Inventory</h3>
          <div className="flex flex-wrap gap-3">
            <div>
              <label htmlFor="filterBranch" className="block text-xs font-semibold text-slate-600 mb-1">
                Filter Branch
              </label>
              <select
                id="filterBranch"
                value={filterBranch}
                onChange={(e) => setFilterBranch(e.target.value)}
                className="border border-slate-300 rounded-md px-3 py-1.5 text-xs bg-white"
              >
                <option value="">All Branches</option>
                {Object.values(world.branches).map((b) => (
                  <option key={b.branchId} value={b.branchId}>{b.branchId}</option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="filterMed" className="block text-xs font-semibold text-slate-600 mb-1">
                Filter Medicine
              </label>
              <select
                id="filterMed"
                value={filterMedicine}
                onChange={(e) => setFilterMedicine(e.target.value)}
                className="border border-slate-300 rounded-md px-3 py-1.5 text-xs bg-white"
              >
                <option value="">All Medicines</option>
                {ho.medicines.map((m) => (
                  <option key={m.medicineId} value={m.medicineId}>{m.brandName}</option>
                ))}
              </select>
            </div>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase">
                <th className="py-2 text-left">Branch</th>
                <th className="py-2 text-left">Batch</th>
                <th className="py-2 text-left">Medicine</th>
                <th className="py-2 text-left">Expiry</th>
                <th className="py-2 text-right">Units</th>
                <th className="py-2 text-left pl-4">Status</th>
              </tr>
            </thead>
            <tbody>
              {filteredBatches.slice(0, 18).map((b) => (
                <tr key={`${b.branchId}-${b.batchNumber}`} className="border-b border-slate-100">
                  <td className="py-2 font-mono-num">{b.branchId}</td>
                  <td className="py-2 font-mono-num font-medium">{b.batchNumber}</td>
                  <td className="py-2">{b.medicineId}</td>
                  <td className="py-2 font-mono-num">{b.expiryDate}</td>
                  <td className="py-2 text-right font-mono-num font-semibold">{b.quantityUnits}</td>
                  <td className="py-2 pl-4 font-semibold">
                    <span className={b.status === 'ACTIVE' ? 'text-emerald-700' : 'text-red-700'}>
                      {b.status}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Bottom 2-column: Prescription Register & Reorder Suggestions */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white border border-slate-200 rounded-lg p-5">
          <h3 className="text-sm font-semibold text-slate-900 mb-3">Central Prescription Register (FR8)</h3>
          {rxSales.length === 0 ? (
            <p className="text-xs text-slate-500">No synchronized prescription sales yet.</p>
          ) : (
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500">
                  <th className="py-2 text-left">Branch</th>
                  <th className="py-2 text-left">Patient</th>
                  <th className="py-2 text-left">Prescriber</th>
                  <th className="py-2 text-left">Receipt</th>
                </tr>
              </thead>
              <tbody>
                {rxSales.map((s) => (
                  <tr key={s.saleId} className="border-b border-slate-100">
                    <td className="py-2 font-mono-num">{s.branchId}</td>
                    <td className="py-2">{s.prescription?.patientName}</td>
                    <td className="py-2 font-mono-num">{s.prescription?.prescriberRegNo}</td>
                    <td className="py-2 font-mono-num">{s.receiptNumber}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <div className="bg-white border border-slate-200 rounded-lg p-5">
          <h3 className="text-sm font-semibold text-slate-900 mb-3">Reorder Suggestions Sample (FR9)</h3>
          <table className="w-full text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500">
                <th className="py-2 text-left">Branch</th>
                <th className="py-2 text-left">Medicine</th>
                <th className="py-2 text-right">Reorder Pt</th>
                <th className="py-2 text-right">Avail</th>
                <th className="py-2 text-right">Order Qty</th>
              </tr>
            </thead>
            <tbody>
              {reorderRows.slice(0, 8).map((r) => (
                <tr key={`${r.branchId}-${r.medicineId}`} className="border-b border-slate-100">
                  <td className="py-2 font-mono-num">{r.branchId}</td>
                  <td className="py-2">{r.label}</td>
                  <td className="py-2 text-right font-mono-num">{r.reorderPointUnits}</td>
                  <td className="py-2 text-right font-mono-num">{r.avail}</td>
                  <td className={`py-2 text-right font-mono-num font-semibold ${r.suggestedOrderUnits > 0 ? 'text-amber-700' : 'text-emerald-700'}`}>
                    {r.suggestedOrderUnits}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
