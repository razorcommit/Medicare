package com.medicare.web.service;

/** Kesalahan validasi yang aman ditampilkan ke pasien. */
public class ValidasiException extends RuntimeException {
    public ValidasiException(String message) {
        super(message);
    }
}
