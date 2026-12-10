package com.example.demo.service;

import com.example.demo.model.Call;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

public interface CallHistoryRepository {
    void save(Call call) throws IOException;
    List<Call> findByDate(LocalDate date) throws IOException;
}
