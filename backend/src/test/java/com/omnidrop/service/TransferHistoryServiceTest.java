package com.omnidrop.service;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.controller.TransferHistoryController;
import com.omnidrop.model.TransferProgress;
import com.omnidrop.model.TransferState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransferHistoryServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsHistoryToDiskAndSupportsClearViaController() throws Exception {
        OmniDropProperties properties = new OmniDropProperties();
        properties.getStorage().setCheckpointsDir(tempDir.resolve("checkpoints").toString());

        TransferHistoryService service = new TransferHistoryService(properties);
        TransferProgress first = TransferProgress.of("t-1", "SENDER", "a.pdf", 1000, 1000);
        first.setState(TransferState.COMPLETED);
        first.setPeerName("Alice");
        service.record(first);

        TransferProgress second = TransferProgress.of("t-2", "RECEIVER", "b.zip", 500, 2000);
        second.setState(TransferState.FAILED);
        second.setErrorMessage("Rejected");
        service.record(second);

        // Reload from disk in a fresh service instance
        TransferHistoryService reloaded = new TransferHistoryService(properties);
        assertEquals(2, reloaded.getHistory().size());
        assertEquals("t-2", reloaded.getHistory().get(0).getTransferId());

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TransferHistoryController(reloaded)).build();
        mockMvc.perform(get("/api/v1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].fileName").value("b.zip"));

        mockMvc.perform(delete("/api/v1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLEARED"));

        assertEquals(0, reloaded.getHistory().size());
    }
}
