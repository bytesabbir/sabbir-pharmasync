package com.pharmasync.shared.dto;

import java.time.Instant;
import java.util.List;

public record CatalogueDeltaDto(
        Instant serverTimestamp,
        List<MedicineDto> medicines,
        List<PriceUpdateDto> priceUpdates,
        List<RecallDto> recalls,
        List<StockTransferDto> incomingTransfers
) {}
