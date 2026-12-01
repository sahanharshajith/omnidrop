package com.omnidrop.controller;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.discovery.UdpDiscoveryService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HealthControllerTest {

    @Test
    void returnsHealthWithHttpPortAndLanUrls() throws Exception {
        OmniDropProperties properties = new OmniDropProperties();
        properties.getNode().setName("Test-Node");
        properties.getNetwork().setTcpPort(9090);
        properties.getNetwork().setUdpPort(8888);

        UdpDiscoveryService discoveryService = mock(UdpDiscoveryService.class);
        when(discoveryService.isRunning()).thenReturn(true);

        HealthController controller = new HealthController(properties, discoveryService, 8080);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.nodeName").value("Test-Node"))
                .andExpect(jsonPath("$.httpPort").value(8080))
                .andExpect(jsonPath("$.ipAddresses").isArray())
                .andExpect(jsonPath("$.lanUrls").isArray())
                .andExpect(jsonPath("$.lanUrls[0]").value(org.hamcrest.Matchers.startsWith("http://")));
    }
}
