package com.pharmasync.branch.pattern.strategy;

import com.pharmasync.branch.entity.BatchEntity;

public record PickedBatchSlice(
        BatchEntity batch,
        int unitsPicked
) {}
