package com.omnidrop.recovery;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResumeProtocolHandlerTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Offsets snap down to a chunk boundary and never pass the bytes on disk")
    void agreedOffset() {
        assertEquals(0, ResumeProtocolHandler.alignDown(0, 65536));
        assertEquals(0, ResumeProtocolHandler.alignDown(1000, 65536));
        assertEquals(65536, ResumeProtocolHandler.alignDown(70000, 65536));
        assertEquals(32768, ResumeProtocolHandler.agreedOffset(40000, 50000, 32768));
        assertEquals(32768, ResumeProtocolHandler.agreedOffset(99999, 40000, 32768));
    }

    @Test
    @DisplayName("FileChannel.position seeks to the resume offset")
    void seek() throws Exception {
        Path file = tempDir.resolve("source.bin");
        Files.writeString(file, "abcdefghijklmnopqrstuvwxyz", StandardCharsets.US_ASCII);

        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r");
             FileChannel channel = raf.getChannel()) {
            ResumeProtocolHandler.seek(channel, 10);
            assertEquals(10, channel.position());
            ByteBuffer one = ByteBuffer.allocate(1);
            assertEquals(1, channel.read(one));
            assertEquals((byte) 'k', one.array()[0]);
        }
    }
}
