package com.omnidrop.recovery;

import com.omnidrop.model.Checkpoint;
import com.omnidrop.model.FileMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.util.List;

/**
 * ============================================================================
 * MEMBER 5 RESPONSIBILITY: Transfer Recovery & Integrity Module
 * ============================================================================
 * Concepts:
 * - java.nio.channels.FileChannel
 * - java.io.RandomAccessFile (Direct byte positioning / seeking)
 * - Checkpoint state persistence & retrieval
 * - SHA-256 cryptographic checksum calculation and integrity enforcement
 * ============================================================================
 */
@Service
public class TransferRecoveryManager {

    private static final Logger log = LoggerFactory.getLogger(TransferRecoveryManager.class);

    private final CheckpointStore checkpointStore;

    public TransferRecoveryManager(CheckpointStore checkpointStore) {
        this.checkpointStore = checkpointStore;
    }

    public void saveCheckpoint(Checkpoint checkpoint) {
        if (checkpointStore == null || checkpoint == null || checkpoint.getTransferId() == null) {
            return;
        }
        checkpointStore.save(checkpoint);
    }

    public Checkpoint getCheckpoint(String transferId) {
        if (checkpointStore == null || transferId == null) {
            return null;
        }
        return checkpointStore.get(transferId);
    }

    public List<Checkpoint> getInterruptedTransfers() {
        if (checkpointStore == null) {
            return List.of();
        }
        return checkpointStore.getAll();
    }

    public void deleteCheckpoint(String transferId) {
        if (checkpointStore == null || transferId == null) {
            return;
        }
        checkpointStore.delete(transferId);
    }

    /**
     * Receiver-side checkpoint written after each acknowledged chunk.
     */
    public void recordReceiverCheckpoint(FileMetadata metadata,
                                         long bytesReceived,
                                         int chunkIndex,
                                         File partFile,
                                         String peerIp) {
        if (metadata == null || metadata.getTransferId() == null || partFile == null) {
            return;
        }
        Checkpoint checkpoint = new Checkpoint(
                metadata.getTransferId(),
                metadata.getFileName(),
                metadata.getFileSize(),
                bytesReceived,
                chunkIndex,
                metadata.getSha256Checksum(),
                partFile.getAbsolutePath());
        checkpoint.setRole("RECEIVER");
        checkpoint.setPeerIp(peerIp);
        checkpoint.setPeerTcpPort(metadata.getSenderTcpPort());
        checkpoint.setLastUpdatedTimestamp(System.currentTimeMillis());
        saveCheckpoint(checkpoint);
    }

    /**
     * Inspects a partial file and confirms its current valid byte length using FileChannel.
     */
    public long verifyPartialFileLength(String partFilePath) {
        if (partFilePath == null) {
            return 0;
        }
        File file = new File(partFilePath);
        if (!file.exists()) {
            return 0;
        }

        try (RandomAccessFile raf = new RandomAccessFile(file, "r");
             FileChannel channel = raf.getChannel()) {
            return channel.size();
        } catch (Exception e) {
            log.error("Failed to inspect FileChannel for {}: {}", partFilePath, e.getMessage());
            return 0;
        }
    }

    /**
     * Verifies that the completed file matches the expected SHA-256 hash.
     */
    public boolean verifyFileIntegrity(File file, String expectedSha256) {
        boolean matches = ChecksumValidator.matches(file, expectedSha256);
        if (!matches) {
            log.error("SHA-256 verification failed for {}", file != null ? file.getName() : "null");
        }
        return matches;
    }
}
