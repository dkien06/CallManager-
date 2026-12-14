package com.example.demo.model;

import java.time.Duration;

public record StaffMonthlyStats(
        String staffId,
        String staffName,
        int callCount,
        Duration totalDuration
) {
    public double totalHours() {
        return totalDuration == null ? 0.0 : totalDuration.toMillis() / 3_600_000.0;
    }
}
