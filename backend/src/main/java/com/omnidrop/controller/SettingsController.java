package com.omnidrop.controller;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.discovery.UdpDiscoveryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Exposes runtime node configuration (display name, downloads folder, chunk size)
 * so users can customize OmniDrop from the web UI without editing application.properties.
 */
@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    private static final int MIN_CHUNK_BYTES = 4096;
    private static final int MAX_CHUNK_BYTES = 1048576;

    private final OmniDropProperties properties;
    private final UdpDiscoveryService discoveryService;

    public SettingsController(OmniDropProperties properties, UdpDiscoveryService discoveryService) {
        this.properties = properties;
        this.discoveryService = discoveryService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getSettings() {
        return ResponseEntity.ok(buildSnapshot());
    }

    @PutMapping
    public ResponseEntity<Map<String, Object>> updateSettings(@RequestBody Map<String, Object> body) {
        if (body.containsKey("nodeName")) {
            Object rawName = body.get("nodeName");
            String name = rawName == null ? "" : rawName.toString().trim();
            if (name.isEmpty() || name.length() > 64) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Node name must be between 1 and 64 characters."));
            }
            properties.getNode().setName(name);
        }

        if (body.containsKey("downloadsDir")) {
            Object rawDir = body.get("downloadsDir");
            String dir = rawDir == null ? "" : rawDir.toString().trim();
            if (dir.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Downloads directory cannot be blank."));
            }
            try {
                Path normalized = Paths.get(dir).normalize();
                Files.createDirectories(normalized);
                properties.getStorage().setDownloadsDir(normalized.toString());
            } catch (IOException | RuntimeException e) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Invalid downloads directory: " + e.getMessage()));
            }
        }

        if (body.containsKey("chunkSizeBytes") && body.get("chunkSizeBytes") != null) {
            int chunkSize;
            try {
                chunkSize = Integer.parseInt(body.get("chunkSizeBytes").toString());
            } catch (NumberFormatException e) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Chunk size must be a valid integer."));
            }
            if (chunkSize < MIN_CHUNK_BYTES || chunkSize > MAX_CHUNK_BYTES) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Chunk size must be between 4096 and 1048576 bytes."));
            }
            properties.getTransfer().setChunkSizeBytes(chunkSize);
        }

        if (body.containsKey("requireConsent") && body.get("requireConsent") != null) {
            boolean requireConsent = Boolean.parseBoolean(body.get("requireConsent").toString());
            properties.getTransfer().setRequireConsent(requireConsent);
        }

        // Re-broadcast beacon so nearby peers immediately see updated node name
        if (discoveryService != null && discoveryService.isRunning()) {
            discoveryService.triggerManualBroadcast();
        }

        return ResponseEntity.ok(buildSnapshot());
    }

    private Map<String, Object> buildSnapshot() {
        Map<String, Object> map = new HashMap<>();
        map.put("nodeName", properties.getNode().getName());
        map.put("nodeId", properties.getNode().getId());
        map.put("downloadsDir", properties.getStorage().getDownloadsDir());
        map.put("checkpointsDir", properties.getStorage().getCheckpointsDir());
        map.put("chunkSizeBytes", properties.getTransfer().getChunkSizeBytes());
        map.put("requireConsent", properties.getTransfer().isRequireConsent());
        map.put("tcpPort", properties.getNetwork().getTcpPort());
        map.put("udpPort", properties.getNetwork().getUdpPort());
        return map;
    }
}
