package com.pharmasync.headoffice.entity;

import com.pharmasync.shared.enums.TransferStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "central_transfers")
public class CentralTransferEntity {
    @Id
    private UUID transferId;

    @Column(nullable = false, length = 30)
    private String sourceBranchId;

    @Column(nullable = false, length = 30)
    private String destinationBranchId;

    @Column(nullable = false, length = 40)
    private String medicineId;

    @Column(nullable = false, length = 60)
    private String batchNumber;

    @Column(nullable = false)
    private int dispatchedQuantityUnits;

    private Integer receivedQuantityUnits;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferStatus status;

    @Column(nullable = false)
    private Instant dispatchedAt;

    private Instant receivedAt;
    private String discrepancyNote;

    public UUID getTransferId() { return transferId; }
    public void setTransferId(UUID transferId) { this.transferId = transferId; }

    public String getSourceBranchId() { return sourceBranchId; }
    public void setSourceBranchId(String sourceBranchId) { this.sourceBranchId = sourceBranchId; }

    public String getDestinationBranchId() { return destinationBranchId; }
    public void setDestinationBranchId(String destinationBranchId) { this.destinationBranchId = destinationBranchId; }

    public String getMedicineId() { return medicineId; }
    public void setMedicineId(String medicineId) { this.medicineId = medicineId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public int getDispatchedQuantityUnits() { return dispatchedQuantityUnits; }
    public void setDispatchedQuantityUnits(int dispatchedQuantityUnits) { this.dispatchedQuantityUnits = dispatchedQuantityUnits; }

    public Integer getReceivedQuantityUnits() { return receivedQuantityUnits; }
    public void setReceivedQuantityUnits(Integer receivedQuantityUnits) { this.receivedQuantityUnits = receivedQuantityUnits; }

    public TransferStatus getStatus() { return status; }
    public void setStatus(TransferStatus status) { this.status = status; }

    public Instant getDispatchedAt() { return dispatchedAt; }
    public void setDispatchedAt(Instant dispatchedAt) { this.dispatchedAt = dispatchedAt; }

    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }

    public String getDiscrepancyNote() { return discrepancyNote; }
    public void setDiscrepancyNote(String discrepancyNote) { this.discrepancyNote = discrepancyNote; }
}
