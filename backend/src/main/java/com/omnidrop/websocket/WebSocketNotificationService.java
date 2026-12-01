package com.omnidrop.websocket;

import com.omnidrop.model.PeerDevice;
import com.omnidrop.model.TransferProgress;
import com.omnidrop.service.TransferHistoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * High-level notification service called by networking modules (TCP/UDP)
 * to emit real-time status updates to connected browser interfaces.
 */
@Service
public class WebSocketNotificationService {

    private final TransferWebSocketHandler webSocketHandler;
    private final TransferHistoryService historyService;

    public WebSocketNotificationService(TransferWebSocketHandler webSocketHandler) {
        this(webSocketHandler, null);
    }

    @Autowired
    public WebSocketNotificationService(TransferWebSocketHandler webSocketHandler,
                                        TransferHistoryService historyService) {
        this.webSocketHandler = webSocketHandler;
        this.historyService = historyService;
    }

    public void notifyPeerDiscovered(PeerDevice peer) {
        webSocketHandler.broadcast(new WebSocketEvent("DEVICE_DISCOVERED", peer));
    }

    public void notifyPeerLost(String deviceId) {
        webSocketHandler.broadcast(new WebSocketEvent("DEVICE_LOST", Map.of("deviceId", deviceId)));
    }

    public void notifyTransferOffer(TransferProgress progress) {
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_OFFER", progress));
    }

    public void notifyTransferStarted(TransferProgress progress) {
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_STARTED", progress));
    }

    public void notifyTransferProgress(TransferProgress progress) {
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_PROGRESS", progress));
    }

    public void notifyTransferCompleted(TransferProgress progress) {
        if (historyService != null) historyService.record(progress);
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_COMPLETED", progress));
    }

    public void notifyTransferFailed(TransferProgress progress) {
        if (historyService != null) historyService.record(progress);
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_FAILED", progress));
    }

    public void notifyTransferInterrupted(TransferProgress progress) {
        if (historyService != null) historyService.record(progress);
        webSocketHandler.broadcast(new WebSocketEvent("TRANSFER_INTERRUPTED", progress));
    }

    public void notifyDistributionCompleted(java.util.List<com.omnidrop.model.TransferProgress> results) {
        webSocketHandler.broadcast(new WebSocketEvent("DISTRIBUTION_COMPLETED", results));
    }

    public void notifyDistributionProgress(java.util.Map<String, Object> summary) {
        webSocketHandler.broadcast(new WebSocketEvent("DISTRIBUTION_PROGRESS", summary));
    }
}
