package com.example.demo.model;

public class User {
    private final String name;
    private final String phoneNumber;

    public User(String name, String phoneNumber) {
        this.name = name == null ? "" : name.trim();
        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Số điện thoại không được để trống.");
        }
        this.phoneNumber = phoneNumber.trim();
    }

    public String getName() { return name; }
    public String getPhoneNumber() { return phoneNumber; }
}
