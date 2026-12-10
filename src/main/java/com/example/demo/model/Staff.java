package com.example.demo.model;

public class Staff {
    private final String id;
    private final String name;
    private boolean busy;

    public Staff(String id, String name) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Mã nhân viên không được để trống.");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tên nhân viên không được để trống.");
        this.id = id.trim();
        this.name = name.trim();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public boolean isBusy() { return busy; }
    public void setBusy(boolean busy) { this.busy = busy; }
}
