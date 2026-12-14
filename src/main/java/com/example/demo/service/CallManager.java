package com.example.demo.service;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import com.example.demo.model.Staff;
import com.example.demo.model.StaffMonthlyStats;
import com.example.demo.model.User;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class CallManager implements AutoCloseable {
    private final Queue<Call> callQueue = new ArrayDeque<>();
    private final Queue<Staff> availableStaff = new ArrayDeque<>();
    private final Map<String, Staff> staffById = new LinkedHashMap<>();
    private final Map<String, Call> activeCalls = new LinkedHashMap<>();
    private final Map<String, Call> waitingCalls = new LinkedHashMap<>();
    private final List<Call> callHistory = new ArrayList<>();
    private final int queueCapacity;
    private final CallHistoryRepository historyRepository;
    private final Clock clock;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "call-auto-end");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, ScheduledFuture<?>> scheduledEnds = new HashMap<>();
    private ScheduledFuture<?> midnightRolloverTask;
    private boolean closed;

    public CallManager(int queueCapacity, CallHistoryRepository historyRepository) {
        this(queueCapacity, historyRepository, Clock.systemDefaultZone());
    }

    public CallManager(int queueCapacity, CallHistoryRepository historyRepository, Clock clock) {
        if (queueCapacity < 0) throw new IllegalArgumentException("Sức chứa hàng đợi không hợp lệ.");
        this.queueCapacity = queueCapacity;
        this.historyRepository = Objects.requireNonNull(historyRepository);
        this.clock = Objects.requireNonNull(clock);
        ensureTodayFile();
        scheduleMidnightRollover();
    }

    public synchronized void addStaff(Staff staff) {
        Objects.requireNonNull(staff);
        if (staffById.containsKey(staff.getId())) throw new IllegalArgumentException("Mã nhân viên đã tồn tại.");
        staffById.put(staff.getId(), staff);
        if (!staff.isBusy()) availableStaff.add(staff);
        dispatchWaitingCalls();
    }

    public synchronized Staff addStaff(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tên nhân viên không được để trống.");
        int number = 1;
        String id;
        do { id = String.format(Locale.ROOT, "NV%03d", number++); }
        while (staffById.containsKey(id));
        Staff staff = new Staff(id, name);
        addStaff(staff);
        return staff;
    }

    public synchronized Call receiveCall(User user) throws IOException {
        return receiveCall(user, null);
    }

    /** A null duration means the call ends only when endCall is invoked manually. */
    public synchronized Call receiveCall(User user, Duration duration) throws IOException {
        if (duration != null && (duration.isZero() || duration.isNegative()))
            throw new IllegalArgumentException("Thời lượng cuộc gọi phải lớn hơn 0.");
        Call call = new Call(Objects.requireNonNull(user), now(), duration);
        if (!availableStaff.isEmpty()) {
            startCall(call, availableStaff.remove());
        } else if (callQueue.size() < queueCapacity) {
            call.setStatus(CallStatus.WAITING);
            callQueue.add(call);
            waitingCalls.put(call.getId(), call);
        } else {
            call.finish(now(), CallStatus.REJECTED);
            record(call);
        }
        return call;
    }

    public synchronized void endCall(String callId) throws IOException { finishActive(callId, CallStatus.COMPLETED); }

    public synchronized boolean cancelCall(String callId) throws IOException {
        Call waiting = waitingCalls.remove(callId);
        if (waiting != null) {
            callQueue.remove(waiting);
            waiting.finish(now(), CallStatus.CANCELLED);
            record(waiting);
            return true;
        }
        if (activeCalls.containsKey(callId)) { finishActive(callId, CallStatus.CANCELLED); return true; }
        return false;
    }

    public synchronized void setStaffBusy(String staffId) {
        Staff staff = requireStaff(staffId);
        if (!staff.isBusy()) {
            availableStaff.remove(staff);
            staff.setBusy(true);
        }
    }

    public synchronized void setStaffAvailable(String staffId) {
        Staff staff = requireStaff(staffId);
        if (staff.isBusy()) {
            staff.setBusy(false);
            if (activeCalls.values().stream().noneMatch(call -> call.getStaff() == staff)) availableStaff.add(staff);
        }
        dispatchWaitingCalls();
    }

    public synchronized List<Call> getWaitingCalls() { return List.copyOf(callQueue); }
    public synchronized List<Call> getActiveCalls() { return List.copyOf(activeCalls.values()); }
    public synchronized List<Call> getCallHistory() { return List.copyOf(callHistory); }
    public synchronized List<Staff> getAvailableStaff() { return List.copyOf(availableStaff); }
    public synchronized List<Staff> getStaff() { return List.copyOf(staffById.values()); }
    public int getQueueCapacity() { return queueCapacity; }

    public String getCurrentHistoryFileName() {
        return historyRepository.fileNameFor(now().toLocalDate());
    }

    public String getHistoryFileName(LocalDate date) {
        return historyRepository.fileNameFor(date);
    }

    public List<LocalDate> getAvailableHistoryDates() throws IOException {
        return historyRepository.findAvailableDates();
    }

    public List<Call> getHistoryByDate(LocalDate date) throws IOException {
        return historyRepository.findByDate(date);
    }

    public List<StaffMonthlyStats> getMonthlyStaffStats(YearMonth month) throws IOException {
        List<Call> calls = historyRepository.findByMonth(month);
        Map<String, Duration> durationByStaff = new LinkedHashMap<>();
        Map<String, Integer> countByStaff = new LinkedHashMap<>();
        Map<String, String> knownNames;
        synchronized (this) {
            knownNames = new HashMap<>();
            for (Staff staff : staffById.values()) {
                knownNames.put(staff.getId(), staff.getName());
            }
        }
        for (Call call : calls) {
            Staff staff = call.getStaff();
            Duration actual = call.getActualDuration();
            if (staff == null || staff.getId().isBlank() || actual == null || actual.isNegative()) continue;
            String staffId = staff.getId();
            durationByStaff.merge(staffId, actual, Duration::plus);
            countByStaff.merge(staffId, 1, Integer::sum);
        }
        List<StaffMonthlyStats> result = new ArrayList<>();
        for (var entry : durationByStaff.entrySet()) {
            String staffId = entry.getKey();
            String staffName = knownNames.getOrDefault(staffId, staffId);
            result.add(new StaffMonthlyStats(staffId, staffName, countByStaff.getOrDefault(staffId, 0), entry.getValue()));
        }
        result.sort(Comparator.comparing(StaffMonthlyStats::totalDuration).reversed()
                .thenComparing(StaffMonthlyStats::staffId));
        return List.copyOf(result);
    }

    private void finishActive(String callId, CallStatus status) throws IOException {
        Call call = activeCalls.remove(callId);
        if (call == null) throw new IllegalArgumentException("Không tìm thấy cuộc gọi đang xử lý: " + callId);
        ScheduledFuture<?> scheduledEnd = scheduledEnds.remove(callId);
        if (scheduledEnd != null) scheduledEnd.cancel(false);
        call.finish(now(), status);
        record(call);
        Staff staff = call.getStaff();
        if (!callQueue.isEmpty() && !staff.isBusy()) startCall(callQueue.remove(), staff);
        else if (!staff.isBusy()) availableStaff.add(staff);
        dispatchWaitingCalls();
    }

    private void dispatchWaitingCalls() {
        while (!callQueue.isEmpty() && !availableStaff.isEmpty()) {
            Call call = callQueue.remove();
            waitingCalls.remove(call.getId());
            startCall(call, availableStaff.remove());
        }
    }

    private void startCall(Call call, Staff staff) {
        call.start(staff, now());
        activeCalls.put(call.getId(), call);
        if (call.getCallDuration() != null) {
            long delayNanos;
            try { delayNanos = call.getCallDuration().toNanos(); }
            catch (ArithmeticException tooLong) { delayNanos = Long.MAX_VALUE; }
            ScheduledFuture<?> future = scheduler.schedule(() -> {
                try {
                    endCall(call.getId());
                    System.out.println("[TỰ ĐỘNG] Cuộc gọi " + call.getId() + " đã kết thúc sau "
                            + call.getCallDuration().toSeconds() + " giây.");
                } catch (IOException e) {
                    System.err.println("Không thể lưu lịch sử cuộc gọi " + call.getId() + ": " + e.getMessage());
                } catch (IllegalArgumentException ignored) {
                    // It may already have been ended or cancelled manually.
                }
            }, delayNanos, TimeUnit.NANOSECONDS);
            scheduledEnds.put(call.getId(), future);
        }
    }

    private void record(Call call) throws IOException {
        historyRepository.save(call);
        callHistory.add(call);
    }

    private Staff requireStaff(String staffId) {
        Staff staff = staffById.get(staffId);
        if (staff == null) throw new IllegalArgumentException("Không tìm thấy nhân viên: " + staffId);
        return staff;
    }

    private LocalDateTime now() { return LocalDateTime.now(clock); }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        LocalDateTime closeTime = now();
        while (!callQueue.isEmpty()) {
            Call waiting = callQueue.remove();
            waitingCalls.remove(waiting.getId());
            waiting.finish(closeTime, CallStatus.INTERRUPTED);
            saveOnClose(waiting);
        }
        for (Call active : new ArrayList<>(activeCalls.values())) {
            activeCalls.remove(active.getId());
            active.finish(closeTime, CallStatus.INTERRUPTED);
            saveOnClose(active);
        }
        for (ScheduledFuture<?> future : scheduledEnds.values()) future.cancel(false);
        scheduledEnds.clear();
        if (midnightRolloverTask != null) midnightRolloverTask.cancel(false);
        scheduler.shutdownNow();
    }

    private void ensureTodayFile() {
        try {
            historyRepository.ensureFileForDate(now().toLocalDate());
        } catch (IOException e) {
            System.err.println("Không thể khởi tạo tệp lịch sử hôm nay: " + e.getMessage());
        }
    }

    private synchronized void scheduleMidnightRollover() {
        if (closed) return;
        LocalDateTime current = now();
        LocalDateTime nextMidnight = current.toLocalDate().plusDays(1).atStartOfDay();
        long delayNanos = Math.max(1_000_000L, Duration.between(current, nextMidnight).toNanos());
        midnightRolloverTask = scheduler.schedule(() -> {
            ensureTodayFile();
            scheduleMidnightRollover();
        }, delayNanos, TimeUnit.NANOSECONDS);
    }

    private void saveOnClose(Call call) {
        try { record(call); }
        catch (IOException e) {
            System.err.println("Không thể lưu cuộc gọi " + call.getId() + " khi thoát: " + e.getMessage());
        }
    }
}
