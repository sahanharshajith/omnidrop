package com.omnidrop.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.Checkpoint;
import com.omnidrop.model.FileMetadata;
import com.omnidrop.model.TransferProgress;
import com.omnidrop.model.TransferState;
import com.omnidrop.protocol.FrameConstants;
import com.omnidrop.protocol.FrameDecoder;
import com.omnidrop.protocol.FrameEncoder;
import com.omnidrop.protocol.FrameHeader;
import com.omnidrop.protocol.FrameOpcode;
import com.omnidrop.utils.PathSecurityUtils;
import com.omnidrop.websocket.WebSocketNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * MEMBER 5: RESUME_REQ handshake and byte seek.
 *
 * Two directions share this class:
 * - The receiver reconnects to the sender and sends RESUME_REQ (protocol sequence).
 * - The sender, which still has the source file, seeks with FileChannel and continues the stream.
 */
public final class ResumeProtocolHandler {

    private static final Logger log = LoggerFactory.getLogger(ResumeProtocolHandler.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ResumeProtocolHandler() {}

    /** Round a byte offset down to the start of a chunk so a resume never begins mid-chunk. */
    public static long alignDown(long offset, int chunkSize) {
        if (offset <= 0) {
            return 0;
        }
        if (chunkSize <= 0) {
            return offset;
        }
        return (offset / chunkSize) * (long) chunkSize;
    }

    /**
     * Offset both sides can agree on: not past the bytes actually on disk, and chunk-aligned.
     */
    public static long agreedOffset(long requestedOffset, long bytesOnDisk, int chunkSize) {
        long capped = Math.min(Math.max(requestedOffset, 0), Math.max(bytesOnDisk, 0));
        return alignDown(capped, chunkSize);
    }

    /** Seek the channel to {@code offset}. This is the resumption primitive. */
    public static void seek(FileChannel channel, long offset) throws IOException {
        channel.position(offset);
    }

    public static boolean shouldServe(TransferRecoveryManager recoveryManager, String transferId) {
        if (recoveryManager == null || transferId == null) {
            return false;
        }
        Checkpoint checkpoint = recoveryManager.getCheckpoint(transferId);
        if (checkpoint == null || !"SENDER".equals(checkpoint.getRole())) {
            return false;
        }
        if (checkpoint.getSourceFilePath() == null) {
            return false;
        }
        return new File(checkpoint.getSourceFilePath()).isFile();
    }

    /**
     * Sender side of a receiver-initiated resume. HELLO has already been exchanged.
     * The RESUME_REQ payload is {@code request}. Replies ACCEPT, seeks, then streams.
     */
    public static void serveOutgoingResume(BufferedInputStream in,
                                           BufferedOutputStream out,
                                           TransferRecoveryManager recoveryManager,
                                           WebSocketNotificationService notifications,
                                           OmniDropProperties properties,
                                           FileMetadata request) throws IOException {
        Checkpoint checkpoint = recoveryManager.getCheckpoint(request.getTransferId());
        File source = new File(checkpoint.getSourceFilePath());
        int chunkSize = request.getChunkSize() > 0
                ? request.getChunkSize()
                : properties.getTransfer().getChunkSizeBytes();
        long offset = agreedOffset(request.getStartOffset(), source.length(), chunkSize);

        if (request.getStartOffset() > source.length()) {
            FrameEncoder.writeFrame(out, FrameOpcode.REJECT, 0,
                    "Cannot resume: offset past end of source file".getBytes(StandardCharsets.UTF_8));
            return;
        }

        TransferProgress progress = TransferProgress.of(
                request.getTransferId(), "SENDER", source.getName(), offset, source.length());
        progress.setState(TransferState.TRANSFERRING);
        progress.setPeerIp(checkpoint.getPeerIp());
        progress.setPeerName(checkpoint.getPeerName());
        notifyStarted(notifications, progress);

        FrameEncoder.writeFrame(out, FrameOpcode.ACCEPT, 0,
                String.valueOf(offset).getBytes(StandardCharsets.UTF_8));

        long bytesSent = streamFromOffset(source, offset, chunkSize, out, in, progress, notifications);

        FrameEncoder.writeFrame(out, FrameOpcode.TRANSFER_COMP,
                chunkSize > 0 ? (int) Math.ceil((double) source.length() / chunkSize) : 0,
                new byte[0]);

        FrameHeader compAck = FrameDecoder.readHeader(in);
        FrameDecoder.readPayload(in, compAck);
        if (compAck.opcode() == FrameOpcode.ACK) {
            recoveryManager.deleteCheckpoint(request.getTransferId());
            progress.setState(TransferState.COMPLETED);
            progress.setBytesTransferred(source.length());
            progress.setPercentage(100.0);
            notifyCompleted(notifications, progress);
            log.info("Served resumed transfer {} from offset {} ({} bytes)", request.getTransferId(), offset, bytesSent);
        } else {
            progress.setState(TransferState.FAILED);
            progress.setErrorMessage("Receiver rejected the resumed file");
            notifyFailed(notifications, progress);
        }
    }

    /**
     * Receiver side. Connects to the sender, sends RESUME_REQ, and appends the remaining bytes
     * onto the partial file named by the checkpoint.
     */
    public static void pullResume(Checkpoint checkpoint,
                                  TransferRecoveryManager recoveryManager,
                                  WebSocketNotificationService notifications,
                                  OmniDropProperties properties) throws IOException {
        if (checkpoint.getPeerIp() == null || checkpoint.getPeerIp().isBlank() || checkpoint.getPeerTcpPort() <= 0) {
            throw new IOException("Checkpoint has no sender address to reconnect to");
        }
        if (checkpoint.getPartFilePath() == null) {
            throw new IOException("Checkpoint has no partial file");
        }

        File partFile = new File(checkpoint.getPartFilePath());
        long partialLength = recoveryManager.verifyPartialFileLength(partFile.getAbsolutePath());
        int chunkSize = properties.getTransfer().getChunkSizeBytes();
        long offset = agreedOffset(checkpoint.getLastOffset(), partialLength, chunkSize);

        if (partFile.exists()) {
            try (FileChannel channel = FileChannel.open(partFile.toPath(), java.nio.file.StandardOpenOption.WRITE)) {
                channel.truncate(offset);
            }
        } else if (offset > 0) {
            throw new IOException("Cannot resume: partial file is missing");
        } else if (partFile.getParentFile() != null) {
            partFile.getParentFile().mkdirs();
        }

        FileMetadata request = new FileMetadata(
                checkpoint.getTransferId(),
                checkpoint.getFileName(),
                checkpoint.getFileSize(),
                chunkSize,
                checkpoint.getExpectedSha256());
        request.setStartOffset(offset);
        request.setSenderTcpPort(checkpoint.getPeerTcpPort());

        TransferProgress progress = TransferProgress.of(
                checkpoint.getTransferId(), "RECEIVER", checkpoint.getFileName(), offset, checkpoint.getFileSize());
        progress.setState(TransferState.CONNECTING);
        progress.setPeerIp(checkpoint.getPeerIp());
        progress.setPeerName(checkpoint.getPeerName());
        notifyStarted(notifications, progress);

        int timeout = properties.getTransfer().getSocketTimeoutMs();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(checkpoint.getPeerIp(), checkpoint.getPeerTcpPort()), timeout);
            socket.setSoTimeout(timeout);
            try (BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream());
                 BufferedInputStream in = new BufferedInputStream(socket.getInputStream())) {

                FrameEncoder.writeFrame(out, FrameOpcode.HELLO, 0, new byte[]{FrameConstants.PROTOCOL_VERSION});
                FrameHeader helloAck = FrameDecoder.readHeader(in);
                FrameDecoder.readPayload(in, helloAck);
                if (helloAck.opcode() != FrameOpcode.ACK) {
                    throw new IOException("Resume handshake failed");
                }

                FrameEncoder.writeFrame(out, FrameOpcode.RESUME_REQ, 0, MAPPER.writeValueAsBytes(request));

                FrameHeader response = FrameDecoder.readHeader(in);
                byte[] responseBody = FrameDecoder.readPayload(in, response);
                if (response.opcode() == FrameOpcode.REJECT || response.opcode() == FrameOpcode.ERROR) {
                    throw new IOException("Sender refused resume: " + new String(responseBody, StandardCharsets.UTF_8));
                }
                if (response.opcode() != FrameOpcode.ACCEPT) {
                    throw new IOException("Expected ACCEPT, got " + response.opcode());
                }
                long accepted = parseOffset(responseBody, offset);

                progress.setState(TransferState.TRANSFERRING);
                progress.setBytesTransferred(accepted);
                receiveRemaining(in, out, partFile, accepted, checkpoint, recoveryManager, progress, notifications);

                if (progress.getBytesTransferred() != checkpoint.getFileSize()) {
                    throw new IOException("Incomplete resume: got " + progress.getBytesTransferred()
                            + " of " + checkpoint.getFileSize());
                }
                if (!recoveryManager.verifyFileIntegrity(partFile, checkpoint.getExpectedSha256())) {
                    FrameEncoder.writeFrame(out, FrameOpcode.ERROR, 0,
                            "SHA256 mismatch".getBytes(StandardCharsets.UTF_8));
                    Files.deleteIfExists(partFile.toPath());
                    recoveryManager.deleteCheckpoint(checkpoint.getTransferId());
                    throw new IOException("SHA-256 mismatch after resume");
                }

                File finalFile = finalFileFor(partFile);
                if (finalFile.exists()) {
                    finalFile = PathSecurityUtils.resolveUniqueDestinationPath(finalFile.getParentFile(), finalFile.getName()).toFile();
                }
                Files.move(partFile.toPath(), finalFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                recoveryManager.deleteCheckpoint(checkpoint.getTransferId());
                FrameEncoder.writeFrame(out, FrameOpcode.ACK, request.getTotalChunks(),
                        "VERIFIED".getBytes(StandardCharsets.UTF_8));

                progress.setState(TransferState.COMPLETED);
                progress.setBytesTransferred(checkpoint.getFileSize());
                progress.setPercentage(100.0);
                notifyCompleted(notifications, progress);
                log.info("Resumed transfer {} completed as {}", checkpoint.getTransferId(), finalFile.getAbsolutePath());
            }
        } catch (IOException e) {
            progress.setState(TransferState.INTERRUPTED);
            progress.setErrorMessage(e.getMessage());
            notifyInterrupted(notifications, progress);
            throw e;
        }
    }

    private static long streamFromOffset(File source,
                                         long startOffset,
                                         int chunkSize,
                                         BufferedOutputStream out,
                                         BufferedInputStream in,
                                         TransferProgress progress,
                                         WebSocketNotificationService notifications) throws IOException {
        long bytesSent = startOffset;
        int chunkIndex = chunkSize > 0 ? (int) (startOffset / chunkSize) : 0;
        ByteBuffer buffer = ByteBuffer.allocate(chunkSize);

        try (RandomAccessFile raf = new RandomAccessFile(source, "r");
             FileChannel channel = raf.getChannel()) {
            seek(channel, startOffset);
            while (true) {
                buffer.clear();
                int read = channel.read(buffer);
                if (read == -1) {
                    break;
                }
                if (read == 0) {
                    continue;
                }
                chunkIndex++;
                byte[] payload = new byte[read];
                buffer.flip();
                buffer.get(payload);

                FrameEncoder.writeFrame(out, FrameOpcode.FILE_CHUNK, chunkIndex, payload);
                FrameHeader ack = FrameDecoder.readHeader(in);
                FrameDecoder.readPayload(in, ack);
                if (ack.opcode() != FrameOpcode.ACK || ack.chunkIndex() != chunkIndex) {
                    throw new IOException("Chunk ACK mismatch at chunk " + chunkIndex);
                }
                bytesSent += read;
                progress.setBytesTransferred(bytesSent);
                progress.setCurrentChunk(chunkIndex);
                progress.setPercentage(source.length() > 0 ? (double) bytesSent * 100.0 / source.length() : 100.0);
                if (chunkIndex % 5 == 0 || bytesSent == source.length()) {
                    notifyProgress(notifications, progress);
                }
            }
        }
        return bytesSent;
    }

    private static void receiveRemaining(BufferedInputStream in,
                                         BufferedOutputStream out,
                                         File partFile,
                                         long startOffset,
                                         Checkpoint checkpoint,
                                         TransferRecoveryManager recoveryManager,
                                         TransferProgress progress,
                                         WebSocketNotificationService notifications) throws IOException {
        long bytesReceived = startOffset;
        try (FileOutputStream fos = new FileOutputStream(partFile, startOffset > 0)) {
            boolean finished = false;
            while (!finished) {
                FrameHeader frame = FrameDecoder.readHeader(in);
                if (frame.opcode() == FrameOpcode.FILE_CHUNK) {
                    byte[] chunk = FrameDecoder.readPayload(in, frame);
                    bytesReceived += chunk.length;
                    if (bytesReceived > checkpoint.getFileSize()) {
                        throw new IOException("Sender sent more bytes than offered");
                    }
                    fos.write(chunk);
                    fos.flush();
                    FrameEncoder.writeFrame(out, FrameOpcode.ACK, frame.chunkIndex(), new byte[0]);

                    checkpoint.setLastOffset(bytesReceived);
                    checkpoint.setLastChunkIndex(frame.chunkIndex());
                    checkpoint.setLastUpdatedTimestamp(System.currentTimeMillis());
                    recoveryManager.saveCheckpoint(checkpoint);

                    progress.setBytesTransferred(bytesReceived);
                    progress.setCurrentChunk(frame.chunkIndex());
                    progress.setPercentage(checkpoint.getFileSize() > 0
                            ? (double) bytesReceived * 100.0 / checkpoint.getFileSize()
                            : 100.0);
                    if (frame.chunkIndex() % 5 == 0 || bytesReceived == checkpoint.getFileSize()) {
                        notifyProgress(notifications, progress);
                    }
                } else if (frame.opcode() == FrameOpcode.TRANSFER_COMP) {
                    FrameDecoder.readPayload(in, frame);
                    finished = true;
                } else {
                    throw new IOException("Unexpected opcode during resume: " + frame.opcode());
                }
            }
        }
        progress.setBytesTransferred(bytesReceived);
    }

    private static File finalFileFor(File partFile) {
        String name = partFile.getName();
        if (name.endsWith(".part")) {
            name = name.substring(0, name.length() - ".part".length());
        }
        return new File(partFile.getParentFile(), name);
    }

    public static long parseOffset(byte[] payload, long fallback) {
        if (payload == null || payload.length == 0) {
            return fallback;
        }
        try {
            return Long.parseLong(new String(payload, StandardCharsets.UTF_8).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void notifyStarted(WebSocketNotificationService notifications, TransferProgress progress) {
        if (notifications != null) {
            notifications.notifyTransferStarted(progress);
        }
    }

    private static void notifyProgress(WebSocketNotificationService notifications, TransferProgress progress) {
        if (notifications != null) {
            notifications.notifyTransferProgress(progress);
        }
    }

    private static void notifyCompleted(WebSocketNotificationService notifications, TransferProgress progress) {
        if (notifications != null) {
            notifications.notifyTransferCompleted(progress);
        }
    }

    private static void notifyFailed(WebSocketNotificationService notifications, TransferProgress progress) {
        if (notifications != null) {
            notifications.notifyTransferFailed(progress);
        }
    }

    private static void notifyInterrupted(WebSocketNotificationService notifications, TransferProgress progress) {
        if (notifications != null) {
            notifications.notifyTransferInterrupted(progress);
        }
    }
}
