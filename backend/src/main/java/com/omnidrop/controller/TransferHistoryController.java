package com.omnidrop.controller;

import com.omnidrop.model.TransferHistoryRecord;
import com.omnidrop.service.TransferHistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/history")
public class TransferHistoryController {

    private final TransferHistoryService historyService;

    public TransferHistoryController(TransferHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public ResponseEntity<List<TransferHistoryRecord>> getHistory() {
        return ResponseEntity.ok(historyService.getHistory());
    }

    @DeleteMapping
    public ResponseEntity<Map<String, String>> clearHistory() {
        historyService.clearHistory();
        return ResponseEntity.ok(Map.of("status", "CLEARED"));
    }
}
