package com.example.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityUtilitiesTest {

    @TempDir
    Path tempDir;

    @Test
    void uploadPathIsConfinedToUploadDirectory() throws Exception {
        Path uploads = Files.createDirectories(tempDir.resolve("data/uploads"));
        Path temp = Files.createDirectories(uploads.resolve("temp"));
        Path valid = tempDir.resolve("data/uploads/ok.txt");
        Files.writeString(valid, "ok");
        assertEquals(valid.toRealPath(), UploadStorage.resolveUploadFile(tempDir.toString(), "/data/uploads/ok.txt"));
        assertThrows(SecurityException.class,
                () -> UploadStorage.resolveUploadFile(tempDir.toString(), "/data/uploads/../../secret.txt"));
        assertThrows(SecurityException.class,
                () -> UploadStorage.resolveUploadFile(tempDir.toString(), "../secret.txt"));
        assertThrows(SecurityException.class,
                () -> UploadStorage.resolveUploadFile(tempDir.toString(), "C:/Windows/win.ini"));
        assertThrows(SecurityException.class,
                () -> UploadStorage.resolveUploadFile(tempDir.toString(), "/data/uploads/../../../etc/passwd"));
    }

    @Test
    void uploadedNamesAndKeysCannotEscapeDirectories() {
        assertEquals("evil.txt", UploadStorage.sanitizeFileName("../../evil.txt"));
        assertEquals("evil.txt", UploadStorage.sanitizeFileName("C:\\Users\\a\\evil.txt"));
        assertEquals("report.pdf", UploadStorage.sanitizeFileName(".report.pdf"));
        assertThrows(SecurityException.class, () -> UploadStorage.sanitizeFileName("../.."));
        String key = UploadStorage.safeFileKey("../../arbitrary");
        assertTrue(key.matches("u_[0-9a-f]{32}"));
        assertEquals(key, UploadStorage.safeFileKey("../../arbitrary"));
        assertNotEquals(key, UploadStorage.safeFileKey("another"));
        assertThrows(SecurityException.class, () -> UploadStorage.safeFileKey(" "));
    }

    @Test
    void ticketCategoryIsWhitelistNormalized() {
        assertEquals("产品质量问题", TicketCategories.normalize(" 产品质量问题。 "));
        assertEquals("维修服务", TicketCategories.normalize("“维修服务”"));
        assertNull(TicketCategories.normalize("退款"));
        assertNull(TicketCategories.normalize("产品质量问题，退换货服务"));
        assertNull(TicketCategories.normalize(null));
        assertEquals(10, TicketCategories.ALLOWED.size());
    }
}
