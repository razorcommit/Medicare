package com.medicare.dao;

import com.medicare.db.KoneksiDatabase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Pembantu internal paket db: menaikkan counter (nomor RM / antrean) secara atomik di tabel `counters`. */
final class CounterDb {
    private CounterDb() {}

    /** Menaikkan counter `kunci` sebesar 1 dan mengembalikan nilai barunya. Nomor yang terlewat (jika proses gagal) tidak dipakai ulang. */
    static int naikkan(String kunci) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO counters (kunci, nilai) VALUES (?, 1) "
                                + "ON CONFLICT(kunci) DO UPDATE SET nilai = nilai + 1")) {
                    ps.setString(1, kunci);
                    ps.executeUpdate();
                }
                int nilai;
                try (PreparedStatement ps = conn.prepareStatement("SELECT nilai FROM counters WHERE kunci = ?")) {
                    ps.setString(1, kunci);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        nilai = rs.getInt(1);
                    }
                }
                conn.commit();
                return nilai;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }
}
