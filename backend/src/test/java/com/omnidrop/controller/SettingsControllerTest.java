package com.omnidrop.controller;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.discovery.UdpDiscoveryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SettingsControllerTest {

    @TempDir
    Path tempDir;

    @Test
    void getSettingsReturnsCurrentProperties() throws Exception {
        OmniDropProperties properties = new OmniDropProperties();
        properties.getNode().setName("Lab-Laptop");
        UdpDiscoveryService discoveryService = mock(UdpDiscoveryService.class);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SettingsController(properties, discoveryService)).build();

        mockMvc.perform(get("/api/v1/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodeName").value("Lab-Laptop"))
                .andExpect(jsonPath("$.chunkSizeBytes").value(65536))
                .andExpect(jsonPath("$.tcpPort").value(9090))
                .andExpect(jsonPath("$.udpPort").value(8888));
    }

    @Test
    void updateSettingsAppliesValidValuesAndTriggersBroadcast() throws Exception {
        OmniDropProperties properties = new OmniDropProperties();
        UdpDiscoveryService discoveryService = mock(UdpDiscoveryService.class);
        when(discoveryService.isRunning()).thenReturn(true);

        Path customDir = tempDir.resolve("custom-downloads");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SettingsController(properties, discoveryService)).build();

        String payload = """
                {
                  "nodeName": "Sahan-PC",
                  "downloadsDir": "%s",
                  "chunkSizeBytes": 32768
                }
                """.formatted(customDir.toString().replace("\\", "\\\\"));

        mockMvc.perform(put("/api/v1/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodeName").value("Sahan-PC"))
                .andExpect(jsonPath("$.chunkSizeBytes").value(32768));

        assertEquals("Sahan-PC", properties.getNode().getName());
        assertEquals(32768, properties.getTransfer().getChunkSizeBytes());
        assertTrue(Files.isDirectory(customDir));
        verify(discoveryService).triggerManualBroadcast();
    }

    @Test
    void updateSettingsRejectsBlankNodeNameAndInvalidChunkSize() throws Exception {
        OmniDropProperties properties = new OmniDropProperties();
        UdpDiscoveryService discoveryService = mock(UdpDiscoveryService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SettingsController(properties, discoveryService)).build();

        mockMvc.perform(put("/api/v1/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nodeName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        mockMvc.perform(put("/api/v1/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chunkSizeBytes\":1024}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
