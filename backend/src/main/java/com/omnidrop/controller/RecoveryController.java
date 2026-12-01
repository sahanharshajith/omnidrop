package com.omnidrop.controller;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.Checkpoint;
import com.omnidrop.recovery.ResumeProtocolHandler;
import com.omnidrop.recovery.TransferRecoveryManager;
import com.omnidrop.sender.TcpFileSenderService;
import com.omnidrop.websocket.WebSocketNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/recovery")
public class RecoveryController {

    private static final Logger log = LoggerFactory.getLogger(RecoveryController.class);

    private final TransferRecoveryManager recoveryManager;
    private final TcpFileSenderService senderService;
    private final WebSocketNotificationService notificationService;
    private final OmniDropProperties properties;

    public RecoveryController(TransferRecoveryManager recoveryManager,
                              TcpFileSenderService senderService,
                              WebSocketNotificationService notificationService,
                              OmniDropProperties properties) {
        this.recoveryManager = recoveryManager;
        this.senderService = senderService;
        this.notificationService = notificationService;
        this.properties = properties;
    }

    @GetMapping("/checkpoints")
    public ResponseEntity<List<Checkpoint>> getInterruptedTransfers() {
        return ResponseEntity.ok(recoveryManager.getInterruptedTransfers());
    }

    @GetMapping("/checkpoints/{transferId}")
    public ResponseEntity<Checkpoint> getCheckpointById(@PathVariable String transferId) {
        Checkpoint cp = recoveryManager.getCheckpoint(transferId);
        if (cp == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(cp);
    }

    /**
     * Resume one interrupted transfer.
     * A SENDER checkpoint reconnects and sends RESUME_REQ.
     * A RECEIVER checkpoint connects back to the sender and asks it to continue.
     */
    @PostMapping("/checkpoints/{transferId}/resume")
    public ResponseEntity<?> resume(@PathVariable String transferId) {
        Checkpoint checkpoint = recoveryManager.getCheckpoint(transferId);
        if (checkpoint == null) {
            return ResponseEntity.notFound().build();
        }

        if ("SENDER".equals(checkpoint.getRole())) {
            senderService.resumeTransfer(transferId);
            return ResponseEntity.ok(Map.of(
                    "status", "RESUMING",
                    "role", "SENDER",
                    "transferId", transferId));
        }

        Thread pull = new Thread(() -> {
            try {
                ResumeProtocolHandler.pullResume(checkpoint, recoveryManager, notificationService, properties);
            } catch (Exception e) {
                log.warn("Resume failed for {}: {}", transferId, e.getMessage());
            }
        }, "OmniDrop-Resume-Pull");
        pull.setDaemon(true);
        pull.start();

        return ResponseEntity.ok(Map.of(
                "status", "RESUMING",
                "role", "RECEIVER",
                "transferId", transferId));
    }
}
