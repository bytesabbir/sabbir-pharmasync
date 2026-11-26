package com.pharmasync.branch.pattern.adapter;

import com.pharmasync.branch.entity.SaleEntity;
import com.pharmasync.branch.entity.SaleItemEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MockReceiptPrinterAdapter implements ReceiptPrinterAdapter {

    private static final Logger log = LoggerFactory.getLogger(MockReceiptPrinterAdapter.class);

    @Override
    public String formatAndPrintReceipt(SaleEntity sale) {
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("         PHARMASYNC POS RECEIPT         \n");
        sb.append("Branch  : ").append(sale.getBranchId()).append("\n");
        sb.append("Receipt : ").append(sale.getReceiptNumber()).append("\n");
        sb.append("Cashier : ").append(sale.getCashierUsername()).append("\n");
        sb.append("Time    : ").append(sale.getSoldAt()).append("\n");
        if (sale.getPrescription() != null) {
            sb.append("Rx Reg  : ").append(sale.getPrescription().getPrescriberRegNo()).append("\n");
            sb.append("Patient : ").append(sale.getPrescription().getPatientName()).append("\n");
        }
        sb.append("----------------------------------------\n");
        for (SaleItemEntity item : sale.getItems()) {
            sb.append(String.format("%-12s %-10s x%d %s = BDT %s\n",
                    item.getMedicineId(), item.getBatchNumber(),
                    item.getRequestedQuantity(), item.getUnitLevel(), item.getLineTotal()));
        }
        sb.append("----------------------------------------\n");
        sb.append("TOTAL   : BDT ").append(sale.getTotalAmount()).append("\n");
        sb.append("========================================\n");
        String output = sb.toString();
        log.debug("Printed mock receipt:\n{}", output);
        return output;
    }
}
