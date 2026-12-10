package com.example.demo.service;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import com.example.demo.model.Staff;
import com.example.demo.model.User;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class CsvCallHistoryRepository implements CallHistoryRepository {
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final String LEGACY_HEADER = "callId,receivedTime,customerName,phoneNumber,startTime,endTime,staffId,status";
    private static final String HEADER = LEGACY_HEADER + ",scheduledDuration,actualDuration";
    private final Path directory;

    public CsvCallHistoryRepository(Path directory) { this.directory = directory; }

    @Override
    public synchronized void save(Call call) throws IOException {
        Files.createDirectories(directory);
        Path file = fileFor(call.getReceivedTime().toLocalDate());
        if (Files.exists(file) && Files.size(file) > 0) upgradeLegacyFile(file);
        boolean needsHeader = !Files.exists(file) || Files.size(file) == 0;
        List<String> fields = List.of(
                csv(call.getId()), csv(call.getReceivedTime().toString()), csv(call.getUser().getName()),
                csv(call.getUser().getPhoneNumber()), csv(value(call.getStartTime())), csv(value(call.getEndTime())),
                csv(call.getStaff() == null ? "" : call.getStaff().getId()), csv(call.getStatus().name()),
                csv(call.getCallDuration() == null ? "" : call.getCallDuration().toString()),
                csv(call.getActualDuration() == null ? "" : call.getActualDuration().toString()));
        try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            if (needsHeader) writer.write(HEADER + System.lineSeparator());
            writer.write(String.join(",", fields));
            writer.write(System.lineSeparator());
        }
    }

    @Override
    public synchronized List<Call> findByDate(LocalDate date) throws IOException {
        Path file = fileFor(date);
        if (!Files.exists(file)) return List.of();
        List<Call> calls = new ArrayList<>();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            List<String> row = parseCsv(lines.get(i));
            if (row.size() < 8) continue;
            Duration scheduledDuration = row.size() > 8 && !row.get(8).isBlank()
                    ? Duration.parse(row.get(8)) : null;
            Call call = new Call(row.get(0), new User(row.get(2), row.get(3)),
                    LocalDateTime.parse(row.get(1)), CallStatus.valueOf(row.get(7)), scheduledDuration);
            if (!row.get(6).isBlank()) call.start(new Staff(row.get(6), row.get(6)), LocalDateTime.parse(row.get(4)));
            if (!row.get(5).isBlank()) call.finish(LocalDateTime.parse(row.get(5)), CallStatus.valueOf(row.get(7)));
            calls.add(call);
        }
        return List.copyOf(calls);
    }

    private Path fileFor(LocalDate date) { return directory.resolve(date.format(FILE_DATE) + ".csv"); }
    private static String value(LocalDateTime time) { return time == null ? "" : time.toString(); }
    private static String csv(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static void upgradeLegacyFile(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.get(0).trim().equals(LEGACY_HEADER)) return;
        List<String> upgraded = new ArrayList<>();
        upgraded.add(HEADER);
        for (int i = 1; i < lines.size(); i++) {
            List<String> row = parseCsv(lines.get(i));
            if (row.size() < 8) { upgraded.add(lines.get(i) + ",\"\",\"\""); continue; }
            String actual = "";
            if (!row.get(4).isBlank() && !row.get(5).isBlank()) {
                try { actual = Duration.between(LocalDateTime.parse(row.get(4)), LocalDateTime.parse(row.get(5))).toString(); }
                catch (RuntimeException ignored) { /* Retain the row and leave the derived duration empty. */ }
            }
            row.add("");
            row.add(actual);
            upgraded.add(String.join(",", row.stream().map(CsvCallHistoryRepository::csv).toList()));
        }
        Files.write(file, upgraded, StandardCharsets.UTF_8);
    }

    private static List<String> parseCsv(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { field.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) { fields.add(field.toString()); field.setLength(0); }
            else field.append(c);
        }
        fields.add(field.toString());
        return fields;
    }
}
