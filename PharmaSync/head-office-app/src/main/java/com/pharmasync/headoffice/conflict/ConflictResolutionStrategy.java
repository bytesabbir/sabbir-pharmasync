package com.pharmasync.headoffice.conflict;

import com.pharmasync.headoffice.entity.ConflictRecordEntity;
import java.util.Optional;

/**
 * Strategy pattern interface for deterministic conflict resolution during synchronization (FR5).
 */
public interface ConflictResolutionStrategy<T> {
    Optional<ConflictRecordEntity> evaluateAndResolve(T context);
}
