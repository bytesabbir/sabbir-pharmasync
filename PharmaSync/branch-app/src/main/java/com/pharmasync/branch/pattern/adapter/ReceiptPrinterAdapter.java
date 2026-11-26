package com.pharmasync.branch.pattern.adapter;

import com.pharmasync.branch.entity.SaleEntity;

/**
 * Adapter pattern interface for thermal POS receipt printer integration.
 */
public interface ReceiptPrinterAdapter {
    String formatAndPrintReceipt(SaleEntity sale);
}
