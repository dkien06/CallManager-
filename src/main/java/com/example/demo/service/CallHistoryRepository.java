package com.example.demo.service;

import com.example.demo.model.Call;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public interface CallHistoryRepository {
    void save(Call call) throws IOException;
    List<Call> findByDate(LocalDate date) throws IOException;

    default void ensureFileForDate(LocalDate date) throws IOException {
        // Optional for non-file repositories.
    }

    default List<LocalDate> findAvailableDates() throws IOException {
        return List.of();
    }

    default List<Call> findByMonth(YearMonth month) throws IOException {
        return List.of();
    }

    default String fileNameFor(LocalDate date) {
        return date.toString();
    }
}
