package com.omnidrop.receiver;

import com.omnidrop.controller.TransferConsentController;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransferConsentServiceTest {

    @Test
    void awaitConsentResolvesTrueWhenAcceptedViaController() throws Exception {
        TransferConsentService service = new TransferConsentService();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TransferConsentController(service)).build();

        CompletableFuture<Boolean> waiting = CompletableFuture.supplyAsync(
                () -> service.awaitConsent("xfer-consent-1", 3000));

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!service.isPending("xfer-consent-1") && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }

        mockMvc.perform(post("/api/v1/transfer/consent/xfer-consent-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));

        assertTrue(waiting.get(2, TimeUnit.SECONDS));
    }

    @Test
    void awaitConsentReturnsFalseOnDeclineOrMissingOffer() throws Exception {
        TransferConsentService service = new TransferConsentService();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TransferConsentController(service)).build();

        mockMvc.perform(post("/api/v1/transfer/consent/unknown-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true}"))
                .andExpect(status().isNotFound());

        assertFalse(service.awaitConsent("timeout-id", 50));
    }
}
