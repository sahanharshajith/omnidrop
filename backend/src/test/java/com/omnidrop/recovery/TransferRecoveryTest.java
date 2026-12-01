package com.omnidrop.recovery;

import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.Checkpoint;
import com.omnidrop.model.PeerDevice;
import com.omnidrop.model.TransferProgress;
import com.omnidrop.model.TransferState;
import com.omnidrop.receiver.TcpFileReceiverService;
import com.omnidrop.sender.TcpFileSenderService;
import com.omnidrop.utils.ChecksumUtils;
import com.omnidrop.websocket.TransferWebSocketHandler;
import com.omnidrop.websocket.WebSocketNotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MEMBER 5: disconnect, checkpoint, resume from the saved offset, then SHA-256.
 */
class TransferRecoveryTest {

    @TempDir
    Path tempDir;

    private TcpFileReceiverService receiver;

    @AfterEach
    void tearDown() {
        if (receiver != null) {
            receiver.stopServer();
        }
    }

    @Test
    @DisplayName("A failed connection keeps a sender checkpoint so the transfer can be resumed")
    void failedSendPersistsSenderCheckpoint() throws Exception {
        OmniDropProperties properties = properties("sender-down");
        TransferRecoveryManager recovery = new TransferRecoveryManager(new CheckpointStore(properties));
        TcpFileSenderService sender = new TcpFileSenderService(properties, notifications(), recovery);

        File source = writeRandom(tempDir.resolve("lecture.bin"), 48 * 1024);
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        PeerDevice peer = new PeerDevice("down", "Down", "127.0.0.1", closedPort, 8080, 0);
        assertThrows(Exception.class, () -> sender.sendFile(peer, source, 0));

        assertEquals(1, recovery.getInterruptedTransfers().size());
        Checkpoint checkpoint = recovery.getInterruptedTransfers().get(0);
        assertEquals("SENDER", checkpoint.getRole());
        assertEquals(source.getAbsolutePath(), checkpoint.getSourceFilePath());
        assertEquals(closedPort, checkpoint.getPeerTcpPort());
        assertTrue(source.isFile());
    }

    @Test
    @DisplayName("Sender RESUME_REQ continues a partial file and the SHA-256 matches")
    void senderResumeCompletesPartialFile() throws Exception {
        int port = freePort();
        OmniDropProperties receiverProperties = properties("recv");
        receiverProperties.getNetwork().setTcpPort(port);
        receiverProperties.getTransfer().setChunkSizeBytes(16 * 1024);
        OmniDropProperties senderProperties = properties("sender-side");
        senderProperties.getNetwork().setTcpPort(port);
        senderProperties.getTransfer().setChunkSizeBytes(16 * 1024);

        TransferRecoveryManager receiverRecovery = new TransferRecoveryManager(new CheckpointStore(receiverProperties));
        receiver = new TcpFileReceiverService(receiverProperties, notifications(), receiverRecovery);
        receiver.startServer();

        File source = writeRandom(tempDir.resolve("resume.bin"), 50 * 1024);
        int offset = 16 * 1024;
        File part = tempDir.resolve("recv").resolve("downloads").resolve("resume.bin.part").toFile();
        part.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(Files.readAllBytes(source.toPath()), 0, offset);
        }

        TcpFileSenderService sender = new TcpFileSenderService(senderProperties, notifications(),
                new TransferRecoveryManager(new CheckpointStore(senderProperties)));
        PeerDevice peer = new PeerDevice("local", "Local", "127.0.0.1", port, 8080, 0);
        TransferProgress result = sender.sendFile(peer, source, offset);

        assertEquals(TransferState.COMPLETED, result.getState());
        File received = tempDir.resolve("recv").resolve("downloads").resolve("resume.bin").toFile();
        assertTrue(received.isFile());
        assertArrayEquals(Files.readAllBytes(source.toPath()), Files.readAllBytes(received.toPath()));
        assertEquals(ChecksumUtils.calculateSha256(source), ChecksumUtils.calculateSha256(received));
        assertFalse(part.exists());
    }

    @Test
    @DisplayName("Receiver reconnects with RESUME_REQ and the sender seeks to the checkpoint")
    void receiverPullsRemainingBytes() throws Exception {
        int port = freePort();
        Path senderRoot = tempDir.resolve("sender");
        Path receiverRoot = tempDir.resolve("receiver");
        Files.createDirectories(senderRoot);
        Files.createDirectories(receiverRoot);

        OmniDropProperties senderProperties = propertiesFor(senderRoot);
        senderProperties.getNetwork().setTcpPort(port);
        senderProperties.getTransfer().setChunkSizeBytes(8 * 1024);
        OmniDropProperties receiverProperties = propertiesFor(receiverRoot);
        receiverProperties.getTransfer().setChunkSizeBytes(8 * 1024);

        File source = writeRandom(senderRoot.resolve("clip.dat"), 40 * 1024);
        int offset = 8 * 1024;
        String sha = ChecksumUtils.calculateSha256(source);

        TransferRecoveryManager senderRecovery = new TransferRecoveryManager(new CheckpointStore(senderProperties));
        Checkpoint senderCheckpoint = new Checkpoint("pull-1", "clip.dat", source.length(), offset, 1, sha, null);
        senderCheckpoint.setRole("SENDER");
        senderCheckpoint.setSourceFilePath(source.getAbsolutePath());
        senderCheckpoint.setPeerIp("127.0.0.1");
        senderCheckpoint.setPeerTcpPort(port);
        senderRecovery.saveCheckpoint(senderCheckpoint);

        receiver = new TcpFileReceiverService(senderProperties, notifications(), senderRecovery);
        receiver.startServer();

        File part = receiverRoot.resolve("downloads").resolve("clip.dat.part").toFile();
        part.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(Files.readAllBytes(source.toPath()), 0, offset);
        }

        TransferRecoveryManager receiverRecovery = new TransferRecoveryManager(new CheckpointStore(receiverProperties));
        Checkpoint receiverCheckpoint = new Checkpoint(
                "pull-1", "clip.dat", source.length(), offset, 1, sha, part.getAbsolutePath());
        receiverCheckpoint.setRole("RECEIVER");
        receiverCheckpoint.setPeerIp("127.0.0.1");
        receiverCheckpoint.setPeerTcpPort(port);
        receiverRecovery.saveCheckpoint(receiverCheckpoint);

        ResumeProtocolHandler.pullResume(receiverCheckpoint, receiverRecovery, notifications(), receiverProperties);

        File finished = receiverRoot.resolve("downloads").resolve("clip.dat").toFile();
        assertTrue(finished.isFile());
        assertArrayEquals(Files.readAllBytes(source.toPath()), Files.readAllBytes(finished.toPath()));
        assertEquals(sha, ChecksumUtils.calculateSha256(finished));
        assertFalse(part.exists());
        assertEquals(0, receiverRecovery.getInterruptedTransfers().size());

        // Sender-side cleanup runs on the receiver worker thread right after receiving the final ACK.
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        while (!senderRecovery.getInterruptedTransfers().isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertEquals(0, senderRecovery.getInterruptedTransfers().size());
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private OmniDropProperties properties(String name) {
        return propertiesFor(tempDir.resolve(name));
    }

    private static OmniDropProperties propertiesFor(Path root) {
        OmniDropProperties properties = new OmniDropProperties();
        properties.getTransfer().setChunkSizeBytes(16 * 1024);
        properties.getTransfer().setSocketTimeoutMs(5000);
        properties.getStorage().setDownloadsDir(root.resolve("downloads").toString());
        properties.getStorage().setCheckpointsDir(root.resolve("checkpoints").toString());
        return properties;
    }

    private static WebSocketNotificationService notifications() {
        return new WebSocketNotificationService(new TransferWebSocketHandler(null, null));
    }

    private static File writeRandom(Path path, int size) throws Exception {
        Files.createDirectories(path.getParent());
        byte[] bytes = new byte[size];
        new Random(7).nextBytes(bytes);
        try (FileOutputStream out = new FileOutputStream(path.toFile())) {
            out.write(bytes);
        }
        return path.toFile();
    }
}
