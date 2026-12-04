package com.medicare.model;

public enum Role {
    ADMIN("Admin"), DOKTER("Dokter"), APOTEKER("Apoteker"), KASIR("Kasir"), FINANCE("Finance");

    private final String label;
    Role(String label) { this.label = label; }
    public String getLabel() { return label; }
    @Override public String toString() { return label; }
}
