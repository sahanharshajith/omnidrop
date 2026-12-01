package com.omnidrop.controller;

import com.omnidrop.receiver.TransferConsentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/transfer")
public class TransferConsentController {

    private final TransferConsentService consentService;

    public TransferConsentController(TransferConsentService consentService) {
        this.consentService = consentService;
    }

    @PostMapping("/consent/{transferId}")
    public ResponseEntity<Map<String, Object>> respondToOffer(
            @PathVariable String transferId,
            @RequestBody Map<String, Object> body) {
        boolean accepted = Boolean.parseBoolean(String.valueOf(body.getOrDefault("accepted", false)));
        boolean resolved = consentService.submitDecision(transferId, accepted);
        if (!resolved) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of(
                "transferId", transferId,
                "accepted", accepted
        ));
    }
}
