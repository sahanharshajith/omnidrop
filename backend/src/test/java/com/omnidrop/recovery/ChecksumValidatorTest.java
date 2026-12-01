package com.omnidrop.recovery;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChecksumValidatorTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("SHA-256 of a known string matches the standard digest")
    void knownDigest() throws Exception {
        File file = tempDir.resolve("abc.txt").toFile();
        Files.writeString(file.toPath(), "abc", StandardCharsets.UTF_8);

        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                ChecksumValidator.digest(file));
        assertTrue(ChecksumValidator.matches(file,
                "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"));
    }

    @Test
    @DisplayName("A wrong hash fails and a missing hash is skipped")
    void mismatchAndBlank() throws Exception {
        File file = tempDir.resolve("abc.txt").toFile();
        Files.writeString(file.toPath(), "abc", StandardCharsets.UTF_8);

        assertFalse(ChecksumValidator.matches(file, "0".repeat(64)));
        assertTrue(ChecksumValidator.matches(file, null));
        assertTrue(ChecksumValidator.matches(file, "  "));
    }
}
