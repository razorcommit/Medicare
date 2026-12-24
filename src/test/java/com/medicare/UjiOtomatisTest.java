package com.medicare;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pembungkus JUnit agar "mvn test" (Surefire) menjalankan pengujian
 * otomatis yang sama dengan uji.bat / uji.sh.
 */
class UjiOtomatisTest {

    @BeforeAll
    static void siapkanDatabaseUji() throws IOException {
        Path dir = Path.of("target", "uji-maven");
        Files.createDirectories(dir);
        // Selalu mulai dari database bersih agar hasil uji konsisten.
        Files.deleteIfExists(dir.resolve("uji.db"));
        Files.deleteIfExists(dir.resolve("uji.dat"));
        System.setProperty("medicore.db", dir.resolve("uji.db").toString());
        System.setProperty("medicore.data", dir.resolve("uji.dat").toString());
    }

    @Test
    void seluruhPengujianOtomatisLolos() throws Exception {
        assertEquals(0, UjiOtomatis.jalankan(), "Ada pemeriksaan UjiOtomatis yang gagal");
    }
}
