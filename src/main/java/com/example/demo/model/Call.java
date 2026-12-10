package com.example.demo.model;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.UUID;

public class Call {
    private final String id;
    private final User user;
    private final LocalDateTime receivedTime;
    private final Duration callDuration;
    private Staff staff;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private CallStatus status;

    public Call(User user, LocalDateTime receivedTime) {
        this(UUID.randomUUID().toString(), user, receivedTime, CallStatus.WAITING, null);
    }

    public Call(String id, User user, LocalDateTime receivedTime, CallStatus status) {
        this(id, user, receivedTime, status, null);
    }

    public Call(User user, LocalDateTime receivedTime, Duration callDuration) {
        this(UUID.randomUUID().toString(), user, receivedTime, CallStatus.WAITING, callDuration);
    }

    public Call(String id, User user, LocalDateTime receivedTime, CallStatus status, Duration callDuration) {
        this.id = id;
        this.user = user;
        this.receivedTime = receivedTime;
        this.status = status;
        this.callDuration = callDuration;
    }

    public String getId() { return id; }
    public User getUser() { return user; }
    public Staff getStaff() { return staff; }
    public LocalDateTime getReceivedTime() { return receivedTime; }
    public Duration getCallDuration() { return callDuration; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public CallStatus getStatus() { return status; }
    public Duration getActualDuration() {
        if (startTime == null) return null;
        return Duration.between(startTime, endTime == null ? LocalDateTime.now() : endTime);
    }

    public void start(Staff staff, LocalDateTime time) {
        this.staff = staff;
        this.startTime = time;
        this.status = CallStatus.IN_PROGRESS;
    }

    public void finish(LocalDateTime time, CallStatus finalStatus) {
        this.endTime = time;
        this.status = finalStatus;
    }

    public void setStatus(CallStatus status) { this.status = status; }
}
