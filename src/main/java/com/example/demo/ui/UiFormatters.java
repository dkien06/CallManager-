package com.example.demo.ui;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class UiFormatters {
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    public static final DateTimeFormatter DATE_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter MONTH_VN = DateTimeFormatter.ofPattern("MM/yyyy");
    public static final NumberFormat CURRENCY_VN = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));

    private UiFormatters() {}

    public static TextField numericField(String prompt, String initialValue) {
        TextField field = new TextField(initialValue);
        field.setPromptText(prompt);
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d*") ? change : null));
        return field;
    }

    public static void showError(String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Không thể thực hiện");
        alert.setHeaderText("Thao tác chưa hoàn tất");
        alert.setContentText(text == null ? "Đã xảy ra lỗi." : text);
        alert.showAndWait();
    }

    public static TableView<Call> callTable(ObservableList<Call> rows, boolean includeEnd,
                                            boolean showActualDuration, boolean includeStaff) {
        TableView<Call> table = new TableView<>(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Chưa có cuộc gọi nào."));
        table.getColumns().add(callColumn("MÃ CUỘC GỌI", call -> shortId(call)));
        table.getColumns().add(callColumn("KHÁCH HÀNG",
                call -> call.getUser().getName().isBlank() ? "Khách" : call.getUser().getName()));
        table.getColumns().add(callColumn("SỐ ĐIỆN THOẠI", call -> call.getUser().getPhoneNumber()));
        if (includeStaff) {
            table.getColumns().add(callColumn("NHÂN VIÊN",
                    call -> call.getStaff() == null ? "—" : call.getStaff().getName()));
        }
        table.getColumns().add(callColumn("TRẠNG THÁI", call -> statusText(call.getStatus())));
        table.getColumns().add(callColumn(showActualDuration ? "THỜI LƯỢNG THỰC" : "THỜI LƯỢNG HẸN",
                call -> showActualDuration ? formatDuration(call.getActualDuration())
                        : call.getCallDuration() == null ? "Thủ công" : formatDuration(call.getCallDuration())));
        table.getColumns().add(callColumn("NHẬN LÚC", call -> formatTime(call.getReceivedTime())));
        if (showActualDuration) table.getColumns().add(callColumn("BẮT ĐẦU GỌI", call -> formatTime(call.getStartTime())));
        if (includeEnd) table.getColumns().add(callColumn("KẾT THÚC", call -> formatTime(call.getEndTime())));
        return table;
    }

    public static TableColumn<Call, String> callColumn(String title, Function<Call, String> value) {
        TableColumn<Call, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }

    public static <T> void updateRows(ObservableList<T> rows, List<T> latest, TableView<T> table) {
        if (!rows.equals(latest)) rows.setAll(latest);
        else table.refresh();
    }

    public static void runBackground(Task<?> task) {
        Thread thread = new Thread(task, "history-loader");
        thread.setDaemon(true);
        thread.start();
    }

    public static String formatTime(LocalDateTime value) {
        return value == null ? "—" : TIME.format(value);
    }

    public static String statusText(CallStatus status) {
        return switch (status) {
            case WAITING -> "Đang chờ";
            case IN_PROGRESS -> "Đang xử lý";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Khách đã hủy";
            case REJECTED -> "Từ chối: hàng chờ đầy";
            case INTERRUPTED -> "Dừng khi thoát ứng dụng";
        };
    }

    public static String formatDuration(Duration duration) {
        if (duration == null) return "—";
        long millis = duration.toMillis();
        if (millis < 60_000) return String.format(Locale.ROOT, "%.1f giây", millis / 1000.0);
        return (millis / 60_000) + " phút " + ((millis % 60_000) / 1000) + " giây";
    }

    public static String formatTotalDuration(Duration duration) {
        if (duration == null) return "0 giây";
        long totalSeconds = Math.max(0, duration.toSeconds());
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) return hours + " giờ " + minutes + " phút " + seconds + " giây";
        if (minutes > 0) return minutes + " phút " + seconds + " giây";
        return seconds + " giây";
    }

    public static String formatClock(Duration duration) {
        long seconds = Math.max(0, duration.toSeconds());
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    public static String shortId(Call call) {
        return call.getId().substring(0, Math.min(8, call.getId().length()));
    }
}
