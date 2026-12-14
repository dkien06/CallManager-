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
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class CsvCallHistoryRepository implements CallHistoryRepository {
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final String HEADER =
            "callId,receivedTime,customerName,phoneNumber,startTime,endTime,staffId,status,scheduledDuration,actualDuration";
    private final Path directory;

    public CsvCallHistoryRepository(Path directory) { this.directory = directory; }

    @Override
    public synchronized void save(Call call) throws IOException {
        Files.createDirectories(directory);
        Path file = fileFor(call.getReceivedTime().toLocalDate());
        boolean replaceFile = !Files.exists(file) || Files.size(file) == 0 || !hasCurrentHeader(file);
        List<String> fields = List.of(
                csv(call.getId()), csv(call.getReceivedTime().toString()), csv(call.getUser().getName()),
                csv(call.getUser().getPhoneNumber()), csv(value(call.getStartTime())), csv(value(call.getEndTime())),
                csv(call.getStaff() == null ? "" : call.getStaff().getId()), csv(call.getStatus().name()),
                csv(call.getCallDuration() == null ? "" : call.getCallDuration().toString()),
                csv(call.getActualDuration() == null ? "" : call.getActualDuration().toString()));
        try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                replaceFile ? StandardOpenOption.TRUNCATE_EXISTING : StandardOpenOption.APPEND)) {
            if (replaceFile) writer.write(HEADER + System.lineSeparator());
            writer.write(String.join(",", fields));
            writer.write(System.lineSeparator());
        }
    }

    @Override
    public synchronized List<Call> findByDate(LocalDate date) throws IOException {
        Path file = fileFor(date);
        if (!Files.exists(file)) return List.of();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !HEADER.equals(lines.get(0).trim())) return List.of();
        List<Call> calls = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            List<String> row = parseCsv(lines.get(i));
            if (row.size() < 10) continue;
            Duration scheduledDuration = row.get(8).isBlank() ? null : Duration.parse(row.get(8));
            Call call = new Call(row.get(0), new User(row.get(2), row.get(3)),
                    LocalDateTime.parse(row.get(1)), CallStatus.valueOf(row.get(7)), scheduledDuration);
            if (!row.get(6).isBlank()) call.start(new Staff(row.get(6), row.get(6)), LocalDateTime.parse(row.get(4)));
            if (!row.get(5).isBlank()) call.finish(LocalDateTime.parse(row.get(5)), CallStatus.valueOf(row.get(7)));
            calls.add(call);
        }
        return List.copyOf(calls);
    }

    @Override
    public synchronized void ensureFileForDate(LocalDate date) throws IOException {
        Files.createDirectories(directory);
        Path file = fileFor(date);
        if (!Files.exists(file) || Files.size(file) == 0 || !hasCurrentHeader(file)) {
            try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                writer.write(HEADER + System.lineSeparator());
            }
        }
    }

    @Override
    public synchronized List<LocalDate> findAvailableDates() throws IOException {
        if (!Files.exists(directory)) return List.of();
        List<LocalDate> dates = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            for (Path path : files.toList()) {
                if (!Files.isRegularFile(path)) continue;
                String name = path.getFileName().toString();
                if (!name.endsWith(".csv") || name.length() != 10) continue;
                String stem = name.substring(0, 6);
                try {
                    dates.add(LocalDate.parse(stem, FILE_DATE));
                } catch (DateTimeParseException ignored) {
                    // Ignore non-YYMMDD files.
                }
            }
        }
        dates.sort(Comparator.reverseOrder());
        return List.copyOf(dates);
    }

    @Override
    public synchronized List<Call> findByMonth(YearMonth month) throws IOException {
        List<Call> calls = new ArrayList<>();
        for (LocalDate date : findAvailableDates()) {
            if (YearMonth.from(date).equals(month)) {
                calls.addAll(findByDate(date));
            }
        }
        return List.copyOf(calls);
    }

    @Override
    public String fileNameFor(LocalDate date) {
        return date.format(FILE_DATE) + ".csv";
    }

    private Path fileFor(LocalDate date) { return directory.resolve(fileNameFor(date)); }
    private static String value(LocalDateTime time) { return time == null ? "" : time.toString(); }
    private static String csv(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static boolean hasCurrentHeader(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String firstLine = reader.readLine();
            return firstLine != null && HEADER.equals(firstLine.trim());
        }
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