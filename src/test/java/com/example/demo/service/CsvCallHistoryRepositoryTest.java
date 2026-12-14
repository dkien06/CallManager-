package com.example.demo.service;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import com.example.demo.model.Staff;
import com.example.demo.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvCallHistoryRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void saveAndFindByDate_preservesFieldsAndSpecialCharacters() throws IOException {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        LocalDateTime received = LocalDateTime.of(2026, 12, 13, 9, 30, 0);
        Call call = new Call(new User("Nguyễn, \"An\"", "0901234567"), received, Duration.ofSeconds(45));
        call.start(new Staff("NV001", "Điện thoại viên 1"), received.plusSeconds(2));
        call.finish(received.plusSeconds(47), CallStatus.COMPLETED);

        repo.save(call);

        Path expectedFile = tempDir.resolve("261213.csv");
        assertTrue(Files.exists(expectedFile));

        List<Call> loaded = repo.findByDate(LocalDate.of(2026, 12, 13));
        assertEquals(1, loaded.size());
        Call item = loaded.get(0);
        assertEquals(call.getId(), item.getId());
        assertEquals("Nguyễn, \"An\"", item.getUser().getName());
        assertEquals("0901234567", item.getUser().getPhoneNumber());
        assertEquals("NV001", item.getStaff().getId());
        assertEquals(CallStatus.COMPLETED, item.getStatus());
        assertEquals(Duration.ofSeconds(45), item.getActualDuration());
    }

    @Test
    void ensureFileForDate_findAvailableDates_andFindByMonth() throws IOException {
        CsvCallHistoryRepository repo = new CsvCallHistoryRepository(tempDir);
        repo.ensureFileForDate(LocalDate.of(2026, 11, 10));
        repo.ensureFileForDate(LocalDate.of(2026, 12, 13));

        Call decCall = new Call(new User("Khách A", "0911"), LocalDateTime.of(2026, 12, 12, 10, 0));
        decCall.start(new Staff("NV001", "NV 1"), LocalDateTime.of(2026, 12, 12, 10, 0));
        decCall.finish(LocalDateTime.of(2026, 12, 12, 10, 5), CallStatus.COMPLETED);
        repo.save(decCall);

        List<LocalDate> dates = repo.findAvailableDates();
        assertEquals(List.of(
                LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 12),
                LocalDate.of(2026, 11, 10)
        ), dates);

        List<Call> decCalls = repo.findByMonth(YearMonth.of(2026, 12));
        assertEquals(1, decCalls.size());
        assertEquals("Khách A", decCalls.get(0).getUser().getName());
    }
}
