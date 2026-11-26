package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralTransferEntity;
import com.pharmasync.shared.enums.TransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CentralTransferRepository extends JpaRepository<CentralTransferEntity, UUID> {
    List<CentralTransferEntity> findByDestinationBranchIdAndStatusNot(String destinationBranchId, TransferStatus status);
    List<CentralTransferEntity> findAllByOrderByDispatchedAtDesc();
}
