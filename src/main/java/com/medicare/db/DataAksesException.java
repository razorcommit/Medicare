package com.medicare.db;

/**
 * Kesalahan teknis saat mengakses database. Sengaja unchecked agar lapisan Service
 * tidak perlu meng-import java.sql.*; Service yang menerjemahkannya menjadi pesan ramah pengguna.
 */
public class DataAksesException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public DataAksesException(String pesan, Throwable penyebab) {
        super(pesan, penyebab);
    }
}
