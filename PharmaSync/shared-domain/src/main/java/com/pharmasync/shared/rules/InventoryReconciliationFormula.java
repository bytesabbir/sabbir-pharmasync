package com.pharmasync.shared.rules;

/**
 * QA2: Inventory reconciliation invariant:
 * Current Stock = Receipts - Sales + Returns + NetTransfers + NetAdjustments
 */
public final class InventoryReconciliationFormula {

    private InventoryReconciliationFormula() {
    }

    public static int calculateExpectedStock(
            int receipts,
            int sales,
            int returns,
            int transfersIn,
            int transfersOut,
            int adjustments) {
        return receipts - sales + returns + (transfersIn - transfersOut) + adjustments;
    }

    public static boolean isReconciled(
            int currentStock,
            int receipts,
            int sales,
            int returns,
            int transfersIn,
            int transfersOut,
            int adjustments) {
        return currentStock == calculateExpectedStock(receipts, sales, returns, transfersIn, transfersOut, adjustments);
    }
}
