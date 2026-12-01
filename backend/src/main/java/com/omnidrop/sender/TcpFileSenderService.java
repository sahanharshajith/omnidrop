package com.omnidrop.sender;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.util.function.LongConsumer;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.Checkpoint;
import com.omnidrop.model.FileMetadata;
import com.omnidrop.model.PeerDevice;
import com.omnidrop.model.TransferProgress;
import com.omnidrop.model.TransferState;
import com.omnidrop.protocol.FrameConstants;
import com.omnidrop.protocol.FrameDecoder;
import com.omnidrop.protocol.FrameEncoder;
import com.omnidrop.protocol.FrameHeader;
import com.omnidrop.protocol.FrameOpcode;
import com.omnidrop.recovery.ResumeProtocolHandler;
import com.omnidrop.recovery.TransferRecoveryManager;
import com.omnidrop.utils.ChecksumUtils;
import com.omnidrop.websocket.WebSocketNotificationService;

@Service
public class TcpFileSenderService {

    private static final Logger log =
            LoggerFactory.getLogger(TcpFileSenderService.class);

    private final OmniDropProperties properties;
    private final WebSocketNotificationService notificationService;
    private final TransferRecoveryManager recoveryManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Registry of in-flight transfers, keyed by transferId. */
    private final Map<String, TransferContext> activeTransfers =
            new ConcurrentHashMap<>();

    /** Used by tests that do not exercise recovery. */
    public TcpFileSenderService(
            OmniDropProperties properties,
            WebSocketNotificationService notificationService) {
        this(properties, notificationService, null);
    }

    @Autowired
    public TcpFileSenderService(
            OmniDropProperties properties,
            WebSocketNotificationService notificationService,
            TransferRecoveryManager recoveryManager) {
        this.properties = properties;
        this.notificationService = notificationService;
        this.recoveryManager = recoveryManager;
    }

    /**
     * Blocking entry point.
     */
    public TransferProgress sendFile(
            PeerDevice targetPeer,
            File file,
            long startOffset) throws IOException {

        String transferId = UUID.randomUUID().toString();

        return sendFileInternal(
                transferId,
                targetPeer,
                file,
                startOffset
        );
    }

    /**
     * Non-blocking variant.
     */
    public String sendFileAsync(
            PeerDevice targetPeer,
            File file,
            long startOffset) {

        String transferId = UUID.randomUUID().toString();

        Thread.ofVirtual()
                .name("OmniDrop-Sender-" + transferId.substring(0, 8))
                .start(() -> {
                    try {
                        TransferProgress result = sendFileInternal(
                                transferId,
                                targetPeer,
                                file,
                                startOffset
                        );

                        log.info(
                                "Async transfer {} finished with state {}",
                                transferId,
                                result.getState()
                        );

                    } catch (TransferCancelledException e) {
                        log.info(
                                "Async transfer {} cancelled: {}",
                                transferId,
                                e.getMessage()
                        );

                    } catch (Exception e) {
                        log.warn(
                                "Async transfer {} failed: {}",
                                transferId,
                                e.getMessage()
                        );
                    }
                });

        return transferId;
    }

    /**
     * Core transfer implementation.
     */
    private TransferProgress sendFileInternal(
            String transferId,
            PeerDevice targetPeer,
            File file,
            long startOffset) throws IOException {

        return sendFileInternal(transferId, targetPeer, file, startOffset, bytes -> {});
    }

    public TransferProgress sendFile(PeerDevice peer, File file, LongConsumer acknowledged)
            throws IOException {
        return sendFileInternal(UUID.randomUUID().toString(), peer, file, 0, acknowledged);
    }

    private TransferProgress sendFileInternal(String transferId, PeerDevice targetPeer, File file, long startOffset,
                                              LongConsumer acknowledged) throws IOException {
        long fileSize = file.length();

        int chunkSize =
                properties.getTransfer().getChunkSizeBytes();

        String sha256 =
                ChecksumUtils.calculateSha256(file);

        FileMetadata metadata = new FileMetadata(
                transferId,
                file.getName(),
                fileSize,
                chunkSize,
                sha256
        );

        startOffset = ResumeProtocolHandler.alignDown(startOffset, chunkSize);
        metadata.setStartOffset(startOffset);
        metadata.setSenderTcpPort(properties.getNetwork().getTcpPort());

        TransferProgress progress = TransferProgress.of(
                transferId,
                "SENDER",
                file.getName(),
                startOffset,
                fileSize
        );

        progress.setPeerName(targetPeer.getDeviceName());
        progress.setPeerIp(targetPeer.getIpAddress());
        progress.setTotalChunks(metadata.getTotalChunks());
        progress.setState(TransferState.CONNECTING);

        TransferContext ctx = new TransferContext(
                transferId,
                targetPeer,
                file,
                progress
        );
        ctx.setSha256(sha256);

        activeTransfers.put(transferId, ctx);
        persistSenderCheckpoint(ctx);

        notificationService.notifyTransferStarted(progress);

        log.info(
                "Initiating TCP connection to {}:{} for file '{}' ({} bytes, transferId={})",
                targetPeer.getIpAddress(),
                targetPeer.getTcpPort(),
                file.getName(),
                fileSize,
                transferId
        );

        try (Socket socket = new Socket()) {

            socket.connect(
                    new InetSocketAddress(
                            targetPeer.getIpAddress(),
                            targetPeer.getTcpPort()
                    ),
                    properties.getTransfer().getSocketTimeoutMs()
            );

            socket.setSoTimeout(
                    properties.getTransfer().getSocketTimeoutMs()
            );

            try (BufferedOutputStream out =
                         new BufferedOutputStream(socket.getOutputStream());

                 BufferedInputStream in =
                         new BufferedInputStream(socket.getInputStream())) {

                // Step 1: Handshake HELLO
                FrameEncoder.writeFrame(
                        out,
                        FrameOpcode.HELLO,
                        0,
                        new byte[]{FrameConstants.PROTOCOL_VERSION}
                );

                FrameHeader helloAck = FrameDecoder.readHeader(in);
                FrameDecoder.readPayload(in, helloAck);

                if (helloAck.opcode() != FrameOpcode.ACK) {
                    throw new IOException(
                            "Handshake failed, receiver sent opcode: "
                                    + helloAck.opcode()
                    );
                }

                // Step 2: FILE_OFFER for a new transfer, RESUME_REQ when continuing from an offset
                byte[] offerPayload = objectMapper
                        .writeValueAsString(metadata)
                        .getBytes(StandardCharsets.UTF_8);

                FrameOpcode offerOpcode = startOffset > 0
                        ? FrameOpcode.RESUME_REQ
                        : FrameOpcode.FILE_OFFER;

                FrameEncoder.writeFrame(
                        out,
                        offerOpcode,
                        0,
                        offerPayload
                );

                // Step 3: Wait for ACCEPT or REJECT
                FrameHeader response = FrameDecoder.readHeader(in);
                byte[] responseBody = FrameDecoder.readPayload(in, response);

                if (response.opcode() == FrameOpcode.REJECT) {

                    progress.setState(TransferState.FAILED);

                    progress.setErrorMessage(
                            "Receiver rejected the file offer."
                    );

                    notificationService.notifyTransferFailed(progress);
                    persistSenderCheckpoint(ctx);

                    return progress;

                } else if (response.opcode() != FrameOpcode.ACCEPT) {

                    throw new IOException(
                            "Unexpected response from receiver: "
                                    + response.opcode()
                    );
                }

                long acceptedOffset = ResumeProtocolHandler.parseOffset(responseBody, startOffset);
                acceptedOffset = ResumeProtocolHandler.alignDown(acceptedOffset, chunkSize);

                // Step 4: Stream file chunks
                progress.setState(TransferState.TRANSFERRING);
                progress.setBytesTransferred(acceptedOffset);

                streamChunks(
                        file,
                        metadata,
                        acceptedOffset,
                        out,
                        in,
                        progress,
                        ctx,
                        acknowledged
                );

                // Step 5: Send TRANSFER_COMP
                FrameEncoder.writeFrame(
                        out,
                        FrameOpcode.TRANSFER_COMP,
                        metadata.getTotalChunks(),
                        new byte[0]
                );

                FrameHeader compAck = FrameDecoder.readHeader(in);
                FrameDecoder.readPayload(in, compAck);

                if (compAck.opcode() == FrameOpcode.ACK) {

                    progress.setState(TransferState.COMPLETED);
                    progress.setBytesTransferred(fileSize);
                    progress.setPercentage(100.0);

                    notificationService.notifyTransferCompleted(progress);
                    if (recoveryManager != null) {
                        recoveryManager.deleteCheckpoint(transferId);
                    }

                    log.info(
                            "Successfully sent file '{}' to {}",
                            file.getName(),
                            targetPeer.getDeviceName()
                    );

                } else {

                    progress.setState(TransferState.FAILED);

                    progress.setErrorMessage(
                            "Receiver reported validation failure on completion."
                    );

                    notificationService.notifyTransferFailed(progress);
                    persistSenderCheckpoint(ctx);
                }
            }

        } catch (TransferCancelledException e) {

            log.info(
                    "Transfer {} cancelled by user at {} bytes",
                    transferId,
                    progress.getBytesTransferred()
            );

            progress.setState(TransferState.INTERRUPTED);

            progress.setErrorMessage("Transfer cancelled by user.");

            notificationService.notifyTransferInterrupted(progress);
            persistSenderCheckpoint(ctx);

            // Keep the context so resumeTransfer() can find it.
            throw e;

        } catch (Exception e) {

            log.error(
                    "TCP transfer failed to {}: {}",
                    targetPeer.getDeviceName(),
                    e.getMessage()
            );

            progress.setState(TransferState.INTERRUPTED);

            progress.setErrorMessage(e.getMessage());

            notificationService.notifyTransferInterrupted(progress);
            persistSenderCheckpoint(ctx);

            throw new IOException(
                    "TCP file transfer failed: " + e.getMessage(),
                    e
            );
        }

        if (progress.getState() == TransferState.COMPLETED) {
            activeTransfers.remove(transferId);
        }

        return progress;
    }

    /**
     * Streams file chunks and reports transfer progress.
     */
    private void streamChunks(
            File file,
            FileMetadata metadata,
            long startOffset,
            BufferedOutputStream out,
            BufferedInputStream in,
            TransferProgress progress,
            TransferContext ctx, LongConsumer acknowledged) throws IOException {

        ByteBuffer buffer = ByteBuffer.allocate(metadata.getChunkSize());

        long bytesSent = startOffset;

        int chunkIndex =
                (int) (startOffset / metadata.getChunkSize());

        long startTime = System.currentTimeMillis();

        try (RandomAccessFile raf = new RandomAccessFile(file, "r");
             FileChannel channel = raf.getChannel()) {

            ResumeProtocolHandler.seek(channel, startOffset);
            if (startOffset > 0) {
                log.info("Resuming transfer from byte offset: {}", startOffset);
            }

            while (true) {

                // Cooperative cancellation check.
                if (ctx.isCancelled()) {
                    throw new TransferCancelledException(
                            "Transfer cancelled by user at chunk "
                                    + chunkIndex
                    );
                }

                buffer.clear();
                int read = channel.read(buffer);
                if (read == -1) {
                    break;
                }
                if (read == 0) {
                    continue;
                }

                chunkIndex++;

                byte[] chunkPayload = new byte[read];
                buffer.flip();
                buffer.get(chunkPayload);

                FrameEncoder.writeFrame(
                        out,
                        FrameOpcode.FILE_CHUNK,
                        chunkIndex,
                        chunkPayload
                );

                FrameHeader ack = FrameDecoder.readHeader(in);
                FrameDecoder.readPayload(in, ack);

                if (ack.opcode() != FrameOpcode.ACK
                        || ack.chunkIndex() != chunkIndex) {

                    throw new IOException(
                            "Chunk ACK mismatch for chunk "
                                    + chunkIndex
                    );
                }

                bytesSent += read;
                acknowledged.accept(bytesSent);

                progress.setBytesTransferred(bytesSent);
                progress.setCurrentChunk(chunkIndex);

                progress.setPercentage(
                        (double) bytesSent * 100.0
                                / metadata.getFileSize()
                );

                long elapsed = Math.max(
                        1,
                        System.currentTimeMillis() - startTime
                );

                double speed =
                        ((double) (bytesSent - startOffset) / elapsed)
                                * 1000.0;

                progress.setSpeedBytesPerSec(speed);

                progress.setSpeedFormatted(
                        String.format(
                                "%.2f MB/s",
                                speed / (1024 * 1024)
                        )
                );

                long remainingBytes =
                        metadata.getFileSize() - bytesSent;

                progress.setEstimatedRemainingSeconds(
                        speed > 0 ? remainingBytes / speed : 0
                );

                if (chunkIndex % 5 == 0
                        || bytesSent == metadata.getFileSize()) {

                    notificationService.notifyTransferProgress(progress);
                    persistSenderCheckpoint(ctx);
                }
            }
        }
    }

    private void persistSenderCheckpoint(TransferContext ctx) {
        if (recoveryManager == null || ctx == null) {
            return;
        }
        TransferProgress progress = ctx.getProgress();
        Checkpoint checkpoint = new Checkpoint(
                ctx.getTransferId(),
                progress.getFileName(),
                progress.getTotalBytes(),
                progress.getBytesTransferred(),
                progress.getCurrentChunk(),
                ctx.getSha256(),
                null);
        checkpoint.setRole("SENDER");
        checkpoint.setSourceFilePath(ctx.getFile().getAbsolutePath());
        checkpoint.setPeerIp(ctx.getPeer().getIpAddress());
        checkpoint.setPeerTcpPort(ctx.getPeer().getTcpPort());
        checkpoint.setPeerName(ctx.getPeer().getDeviceName());
        checkpoint.setLastUpdatedTimestamp(System.currentTimeMillis());
        recoveryManager.saveCheckpoint(checkpoint);
    }

    /**
     * Requests cooperative cancellation.
     */
    public void cancelTransfer(String transferId) {

        TransferContext ctx = activeTransfers.get(transferId);

        if (ctx == null) {

            log.info(
                    "cancelTransfer ignored: no active transfer with id={}",
                    transferId
            );

            return;
        }

        ctx.cancel();

        log.info(
                "cancelTransfer requested for transferId={} (bytesTransferred={})",
                transferId,
                ctx.getProgress().getBytesTransferred()
        );
    }

    /**
     * Resumes an interrupted transfer using the SAME transferId.
     */
    public void resumeTransfer(String transferId) {

        TransferContext ctx = activeTransfers.get(transferId);

        if (ctx == null) {
            ctx = restoreSenderContext(transferId);
            if (ctx != null) {
                activeTransfers.put(transferId, ctx);
            }
        }

        if (ctx == null) {

            log.info(
                    "resumeTransfer ignored: no context for transferId={} (may have completed or been cleaned up)",
                    transferId
            );

            return;
        }

        TransferState state = ctx.getProgress().getState();
        if (state == TransferState.CONNECTING || state == TransferState.TRANSFERRING) {
            log.info("resumeTransfer ignored: transferId={} is still {}", transferId, state);
            return;
        }

        long lastBytes = ResumeProtocolHandler.alignDown(
                ctx.getProgress().getBytesTransferred(),
                properties.getTransfer().getChunkSizeBytes());

        PeerDevice peer = ctx.getPeer();

        File file = ctx.getFile();

        log.info(
                "resumeTransfer requested for transferId={} (resuming from offset {})",
                transferId,
                lastBytes
        );

        // Reset cancellation flag.
        // Reuse the original transferId so the UI updates
        // the existing transfer progress card.
        ctx.clearCancelled();

        Thread.ofVirtual()
                .name("OmniDrop-Resume-" + transferId.substring(0, 8))
                .start(() -> {

                    try {

                        sendFileInternal(
                                transferId,
                                peer,
                                file,
                                lastBytes
                        );

                    } catch (TransferCancelledException ce) {

                        log.info(
                                "Resumed transfer {} cancelled again by user",
                                transferId
                        );

                    } catch (Exception ex) {

                        log.warn(
                                "Resumed transfer {} failed: {}",
                                transferId,
                                ex.getMessage()
                        );
                    }
                });
    }

    /**
     * Snapshot of an in-flight transfer.
     */
    private static final class TransferContext {

        private final String transferId;
        private final PeerDevice peer;
        private final File file;
        private final TransferProgress progress;
        private String sha256;

        private volatile boolean cancelled;

        TransferContext(
                String transferId,
                PeerDevice peer,
                File file,
                TransferProgress progress) {

            this.transferId = transferId;
            this.peer = peer;
            this.file = file;
            this.progress = progress;
        }

        boolean isCancelled() {
            return cancelled;
        }

        void cancel() {
            this.cancelled = true;
        }

        // NEW METHOD: Reset cancellation flag for resume.
        void clearCancelled() {
            this.cancelled = false;
        }

        PeerDevice getPeer() {
            return peer;
        }

        File getFile() {
            return file;
        }

        TransferProgress getProgress() {
            return progress;
        }

        String getTransferId() {
            return transferId;
        }

        String getSha256() {
            return sha256;
        }

        void setSha256(String sha256) {
            this.sha256 = sha256;
        }
    }

    private TransferContext restoreSenderContext(String transferId) {
        if (recoveryManager == null) {
            return null;
        }
        Checkpoint checkpoint = recoveryManager.getCheckpoint(transferId);
        if (checkpoint == null || !"SENDER".equals(checkpoint.getRole()) || checkpoint.getSourceFilePath() == null) {
            return null;
        }
        File file = new File(checkpoint.getSourceFilePath());
        if (!file.isFile()) {
            log.info("resumeTransfer ignored: source file missing for transferId={}", transferId);
            return null;
        }
        PeerDevice peer = new PeerDevice();
        peer.setIpAddress(checkpoint.getPeerIp());
        peer.setTcpPort(checkpoint.getPeerTcpPort());
        peer.setDeviceName(checkpoint.getPeerName() != null ? checkpoint.getPeerName() : "Remote-Peer");

        long offset = ResumeProtocolHandler.alignDown(
                checkpoint.getLastOffset(),
                properties.getTransfer().getChunkSizeBytes());
        TransferProgress progress = TransferProgress.of(
                transferId, "SENDER", checkpoint.getFileName(), offset, checkpoint.getFileSize());
        progress.setState(TransferState.INTERRUPTED);
        progress.setPeerIp(checkpoint.getPeerIp());
        progress.setPeerName(peer.getDeviceName());
        progress.setCurrentChunk(checkpoint.getLastChunkIndex());

        TransferContext ctx = new TransferContext(transferId, peer, file, progress);
        ctx.setSha256(checkpoint.getExpectedSha256());
        return ctx;
    }

    /**
     * Signals user-initiated cancellation.
     */
    public static class TransferCancelledException extends IOException {

        public TransferCancelledException(String message) {
            super(message);
        }
    }
}
