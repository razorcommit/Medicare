package com.medicare.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Resep implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final List<ItemResep> items = new ArrayList<>();

    public void tambah(ItemResep item) { items.add(item); }
    public List<ItemResep> getItems() { return Collections.unmodifiableList(items); }
    public boolean isKosong() { return items.isEmpty(); }

    public double getTotalHarga() {
        double t = 0;
        for (ItemResep i : items) t += i.getSubtotal();
        return t;
    }

    /** Daftar item yang stoknya tidak mencukupi. */
    public List<ItemResep> getItemTidakTersedia() {
        List<ItemResep> r = new ArrayList<>();
        for (ItemResep i : items) if (!i.tersedia()) r.add(i);
        return r;
    }
}
