package com.medicare.model;

public enum MetodeBayar {
    CASH("Cash"), TRANSFER("Transfer");

    private final String label;
    MetodeBayar(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
