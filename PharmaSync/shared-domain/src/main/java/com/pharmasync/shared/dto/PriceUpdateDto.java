package com.pharmasync.shared.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceUpdateDto(
        String regionCode,
        String medicineId,
        BigDecimal newTabletPrice,
        Instant effectiveAt
) {}
