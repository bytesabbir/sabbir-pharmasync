package com.pharmasync.headoffice.controller;

import com.pharmasync.headoffice.service.CentralSyncService;
import com.pharmasync.shared.dto.CatalogueDeltaDto;
import com.pharmasync.shared.dto.SyncBatchRequest;
import com.pharmasync.shared.dto.SyncBatchResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sync")
public class SyncApiController {

    private final CentralSyncService centralSyncService;

    public SyncApiController(CentralSyncService centralSyncService) {
        this.centralSyncService = centralSyncService;
    }

    @PostMapping("/push")
    public SyncBatchResponse pushOperations(@Valid @RequestBody SyncBatchRequest request) {
        return centralSyncService.processSyncBatch(request);
    }

    @GetMapping("/pull")
    public CatalogueDeltaDto pullUpdates(@RequestParam String branchId) {
        return centralSyncService.buildDeltaForBranch(branchId);
    }
}
