package com.omnidrop.receiver;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Coordinates interactive user approval (Accept / Decline) for incoming TCP file offers.
 */
@Service
public class TransferConsentService {

    private final Map<String, CompletableFuture<Boolean>> pendingOffers = new ConcurrentHashMap<>();

    /**
     * Registers a pending transfer offer and blocks until the user responds or timeout expires.
     */
    public boolean awaitConsent(String transferId, long timeoutMs) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        pendingOffers.put(transferId, future);
        try {
            return Boolean.TRUE.equals(future.get(timeoutMs, TimeUnit.MILLISECONDS));
        } catch (Exception e) {
            return false;
        } finally {
            pendingOffers.remove(transferId);
        }
    }

    /**
     * Completes a pending transfer offer from the REST API.
     */
    public boolean submitDecision(String transferId, boolean accepted) {
        CompletableFuture<Boolean> future = pendingOffers.get(transferId);
        if (future == null) {
            return false;
        }
        return future.complete(accepted);
    }

    public boolean isPending(String transferId) {
        return pendingOffers.containsKey(transferId);
    }
}
