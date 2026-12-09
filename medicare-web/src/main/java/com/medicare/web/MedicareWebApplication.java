package com.medicare.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Titik masuk aplikasi web pendaftaran pasien MediCare.
 * Jalankan dengan: mvn spring-boot:run  (atau lewat run.bat)
 */
@SpringBootApplication
public class MedicareWebApplication {

    public static void main(String[] args) {
        SpringApplication.run(MedicareWebApplication.class, args);
    }
}
