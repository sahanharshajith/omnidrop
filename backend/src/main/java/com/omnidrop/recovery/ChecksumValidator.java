package com.omnidrop.recovery;

import com.omnidrop.utils.ChecksumUtils;

import java.io.File;
import java.io.IOException;

/**
 * MEMBER 5: SHA-256 integrity check for a finished transfer.
 */
public final class ChecksumValidator {

    private ChecksumValidator() {}

    public static String digest(File file) throws IOException {
        return ChecksumUtils.calculateSha256(file);
    }

    /**
     * @return true when the file matches the expected hash. A blank expected hash
     *         means the offer did not include one, so the check is skipped.
     */
    public static boolean matches(File file, String expectedSha256) {
        if (expectedSha256 == null || expectedSha256.isBlank()) {
            return true;
        }
        try {
            return digest(file).equalsIgnoreCase(expectedSha256.trim());
        } catch (IOException e) {
            return false;
        }
    }
}
