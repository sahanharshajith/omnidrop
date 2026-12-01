package com.omnidrop.recovery;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.Checkpoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckpointStoreTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("A checkpoint round-trips through a .chk file, including sender fields")
    void roundTrip() {
        OmniDropProperties properties = new OmniDropProperties();
        properties.getStorage().setCheckpointsDir(tempDir.resolve("checkpoints").toString());

        CheckpointStore store = new CheckpointStore(properties);
        Checkpoint checkpoint = new Checkpoint(
                "xfer-1", "notes.pdf", 4096, 1024, 2, "abc", tempDir.resolve("notes.pdf.part").toString());
        checkpoint.setRole("SENDER");
        checkpoint.setPeerIp("127.0.0.1");
        checkpoint.setPeerTcpPort(9090);
        checkpoint.setPeerName("Other-Laptop");
        checkpoint.setSourceFilePath(tempDir.resolve("notes.pdf").toString());
        store.save(checkpoint);

        CheckpointStore reloaded = new CheckpointStore(properties);
        Checkpoint loaded = reloaded.get("xfer-1");
        assertEquals("SENDER", loaded.getRole());
        assertEquals(1024, loaded.getLastOffset());
        assertEquals(2, loaded.getLastChunkIndex());
        assertEquals("127.0.0.1", loaded.getPeerIp());
        assertEquals(9090, loaded.getPeerTcpPort());
        assertEquals("Other-Laptop", loaded.getPeerName());
        assertTrue(loaded.getSourceFilePath().endsWith("notes.pdf"));

        reloaded.delete("xfer-1");
        assertNull(reloaded.get("xfer-1"));
        assertEquals(0, reloaded.getAll().size());
    }
}
