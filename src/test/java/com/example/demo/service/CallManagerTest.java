package com.example.demo.service;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import com.example.demo.model.Staff;
import com.example.demo.model.StaffMonthlyStats;
import com.example.demo.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CallManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void fifoDispatch_queueCapacity_andRejectedCalls() throws IOException {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        try (CallManager manager = new CallManager(1, repo)) {
            Staff s1 = manager.addStaff("NV 1");

            Call c1 = manager.receiveCall(new User("Khách 1", "0901"));
            Call c2 = manager.receiveCall(new User("Khách 2", "0902"));
            Call c3 = manager.receiveCall(new User("Khách 3", "0903"));

            assertEquals(CallStatus.IN_PROGRESS, c1.getStatus());
            assertEquals(s1.getId(), c1.getStaff().getId());
            assertTrue(manager.getAvailableStaff().isEmpty());

            assertEquals(CallStatus.WAITING, c2.getStatus());
            assertEquals(1, manager.getWaitingCalls().size());

            assertEquals(CallStatus.REJECTED, c3.getStatus());
            assertEquals(1, manager.getCallHistory().size());
        }
    }

    @Test
    void endCall_rotatesStaffToEnd_orDispatchesWaitingCall() throws IOException {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        try (CallManager manager = new CallManager(5, repo)) {
            Staff s1 = manager.addStaff("NV 1");
            Staff s2 = manager.addStaff("NV 2");

            Call c1 = manager.receiveCall(new User("K1", "01"));
            Call c2 = manager.receiveCall(new User("K2", "02"));
            Call c3 = manager.receiveCall(new User("K3", "03"));

            assertEquals(s1.getId(), c1.getStaff().getId());
            assertEquals(s2.getId(), c2.getStaff().getId());
            assertEquals(CallStatus.WAITING, c3.getStatus());

            // End c1 -> s1 immediately takes waiting c3
            manager.endCall(c1.getId());
            assertEquals(CallStatus.COMPLETED, c1.getStatus());
            assertEquals(CallStatus.IN_PROGRESS, c3.getStatus());
            assertEquals(s1.getId(), c3.getStaff().getId());

            // End c2 (no waiting calls) -> s2 goes to end of availableStaff
            manager.endCall(c2.getId());
            assertEquals(List.of(s2), manager.getAvailableStaff());
        }
    }

    @Test
    void cancelWaitingCall_andSetStaffBusy_compactsQueues() throws IOException {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        try (CallManager manager = new CallManager(5, repo)) {
            Staff s1 = manager.addStaff("NV 1");
            Staff s2 = manager.addStaff("NV 2");

            manager.setStaffBusy(s1.getId());
            assertEquals(List.of(s2), manager.getAvailableStaff());

            Call active = manager.receiveCall(new User("Đang nghe", "01"));
            assertEquals(s2.getId(), active.getStaff().getId());

            Call w1 = manager.receiveCall(new User("Chờ 1", "02"));
            Call w2 = manager.receiveCall(new User("Chờ 2", "03"));
            assertTrue(manager.cancelCall(w1.getId()));
            assertEquals(CallStatus.CANCELLED, w1.getStatus());
            assertEquals(List.of(w2), manager.getWaitingCalls());

            manager.setStaffAvailable(s1.getId());
            assertEquals(CallStatus.IN_PROGRESS, w2.getStatus());
            assertEquals(s1.getId(), w2.getStaff().getId());
        }
    }

    @Test
    void monthlyStaffStats_aggregatesDurationPerStaff() throws IOException {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-13T03:00:00Z"), ZoneId.of("UTC"));
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        try (CallManager manager = new CallManager(5, repo, fixedClock)) {
            Staff s1 = manager.addStaff("Lan");
            Staff s2 = manager.addStaff("Minh");

            Call c1 = manager.receiveCall(new User("K1", "01"));
            Call c2 = manager.receiveCall(new User("K2", "02"));
            manager.endCall(c1.getId());
            manager.endCall(c2.getId());

            List<StaffMonthlyStats> stats = manager.getMonthlyStaffStats(YearMonth.of(2026, 12));
            assertEquals(2, stats.size());
            assertEquals(1, stats.get(0).callCount());
            assertTrue(stats.stream().anyMatch(s -> s.staffId().equals(s1.getId()) && s.staffName().equals("Lan")));
            assertTrue(stats.stream().anyMatch(s -> s.staffId().equals(s2.getId()) && s.staffName().equals("Minh")));
            assertTrue(repo.findAvailableDates().contains(LocalDate.of(2026, 12, 13)));
        }
    }

    @Test
    void concurrentCalls_maintainConsistentStateWithoutExceptions() throws Exception {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        try (CallManager manager = new CallManager(20, repo)) {
            manager.addStaff("NV 1");
            manager.addStaff("NV 2");
            manager.addStaff("NV 3");

            int threads = 8;
            int callsPerThread = 15;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch startGate = new CountDownLatch(1);
            AtomicInteger errors = new AtomicInteger();

            for (int t = 0; t < threads; t++) {
                final int threadId = t;
                pool.submit(() -> {
                    try {
                        startGate.await();
                        for (int i = 0; i < callsPerThread; i++) {
                            Call c = manager.receiveCall(new User("U-" + threadId + "-" + i, "09" + threadId + i));
                            if (c.getStatus() == CallStatus.IN_PROGRESS && i % 2 == 0) {
                                manager.endCall(c.getId());
                            } else if (c.getStatus() == CallStatus.WAITING && i % 3 == 0) {
                                manager.cancelCall(c.getId());
                            }
                        }
                    } catch (Exception e) {
                        errors.incrementAndGet();
                    }
                });
            }

            startGate.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            assertEquals(0, errors.get());

            int total = manager.getActiveCalls().size()
                    + manager.getWaitingCalls().size()
                    + manager.getCallHistory().size();
            assertEquals(threads * callsPerThread, total);
        }
    }
}
