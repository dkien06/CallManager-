package com.example.demo.ui;

import com.example.demo.model.Call;
import com.example.demo.model.CallStatus;
import com.example.demo.model.StaffMonthlyStats;
import com.example.demo.service.CallManager;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

public class HistoryPageView {
    private final CallManager callManager;
    private final Node view;

    private final ObservableList<LocalDate> availableHistoryDates = FXCollections.observableArrayList();
    private final ObservableList<Call> dailyHistoryRows = FXCollections.observableArrayList();
    private final ObservableList<StaffMonthlyStats> monthlyStatsRows = FXCollections.observableArrayList();

    private FilteredList<Call> filteredDailyHistory;
    private ListView<LocalDate> historyDateList;
    private DatePicker historyDatePicker;
    private Label currentFileBadge;
    private Label daySummaryLabel;
    private ComboBox<Integer> monthBox;
    private Spinner<Integer> yearSpinner;
    private TextField hourlyRateField;
    private Label monthSummaryLabel;
    private TableView<StaffMonthlyStats> monthlyStatsTable;

    public HistoryPageView(CallManager callManager) {
        this.callManager = callManager;
        this.view = buildView();
    }

    public Node getView() {
        return view;
    }

    public void updateCurrentFileBadge() {
        if (currentFileBadge != null) {
            currentFileBadge.setText("Tệp hôm nay: data/calls/" + callManager.getCurrentHistoryFileName()
                    + " · tự chuyển 00:00");
        }
    }

    public void refreshAll() {
        updateCurrentFileBadge();
        Task<List<LocalDate>> task = new Task<>() {
            @Override
            protected List<LocalDate> call() throws Exception {
                return callManager.getAvailableHistoryDates();
            }
        };
        task.setOnSucceeded(event -> {
            List<LocalDate> dates = task.getValue();
            availableHistoryDates.setAll(dates);

            LocalDate currentSelection = historyDateList.getSelectionModel().getSelectedItem();
            if (currentSelection != null && dates.contains(currentSelection)) {
                loadHistoryForDate(currentSelection);
            } else if (!dates.isEmpty()) {
                historyDateList.getSelectionModel().selectFirst();
            } else {
                dailyHistoryRows.clear();
                updateDaySummaryLabel();
            }
            loadMonthlyStats();
        });
        task.setOnFailed(event -> UiFormatters.showError(
                "Không thể đọc danh sách tệp lịch sử: " + task.getException().getMessage()));
        UiFormatters.runBackground(task);
    }

    private Node buildView() {
        VBox content = new VBox(18);
        content.getStyleClass().add("content");

        Label heading = new Label("Lịch sử cuộc gọi & Tổng hợp lương");
        heading.getStyleClass().add("section-title");
        Label intro = new Label("Xem lại các tệp lịch sử theo ngày (YYMMDD.csv) và cộng dồn số giờ trả lời hàng tháng.");
        intro.getStyleClass().add("subtitle");
        VBox titles = new VBox(4, heading, intro);

        currentFileBadge = new Label();
        currentFileBadge.getStyleClass().add("file-badge");
        updateCurrentFileBadge();

        BorderPane topBar = new BorderPane();
        topBar.setLeft(titles);
        topBar.setRight(currentFileBadge);
        BorderPane.setAlignment(currentFileBadge, Pos.CENTER_RIGHT);

        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("data-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Lịch sử theo ngày (YYMMDD)", createDailyHistoryTab()),
                new Tab("Tổng hợp giờ & Tính lương tháng", createMonthlyPayrollTab())
        );

        content.getChildren().addAll(topBar, tabs);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        return scroll;
    }

    private Node createDailyHistoryTab() {
        historyDatePicker = new DatePicker(LocalDate.now());
        historyDatePicker.setMaxWidth(Double.MAX_VALUE);
        historyDatePicker.setOnAction(event -> {
            LocalDate picked = historyDatePicker.getValue();
            if (picked != null) loadHistoryForDate(picked);
        });

        historyDateList = new ListView<>(availableHistoryDates);
        historyDateList.setPlaceholder(new Label("Chưa có tệp lịch sử."));
        historyDateList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (empty || date == null) {
                    setText(null);
                } else {
                    setText(UiFormatters.DATE_VN.format(date) + "  ·  " + callManager.getHistoryFileName(date));
                }
            }
        });
        historyDateList.getSelectionModel().selectedItemProperty().addListener((obs, oldDate, selected) -> {
            if (selected != null) {
                historyDatePicker.setValue(selected);
                loadHistoryForDate(selected);
            }
        });

        Button refreshFiles = new Button("↻  Làm mới danh sách");
        refreshFiles.getStyleClass().add("secondary-button");
        refreshFiles.setMaxWidth(Double.MAX_VALUE);
        refreshFiles.setOnAction(event -> refreshAll());

        Label fileListTitle = new Label("TỆP LỊCH SỬ (YYMMDD.CSV)");
        fileListTitle.getStyleClass().add("summary-heading");
        VBox leftPanel = new VBox(10, fileListTitle, historyDatePicker, historyDateList, refreshFiles);
        leftPanel.setPrefWidth(250);
        leftPanel.setMinWidth(220);
        VBox.setVgrow(historyDateList, Priority.ALWAYS);

        TextField searchField = new TextField();
        searchField.setPromptText("Tìm theo tên khách, SĐT hoặc mã nhân viên...");
        HBox.setHgrow(searchField, Priority.ALWAYS);

        ComboBox<String> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll("Tất cả trạng thái", "Hoàn thành", "Khách đã hủy",
                "Từ chối: hàng chờ đầy", "Dừng khi thoát ứng dụng");
        statusFilter.setValue("Tất cả trạng thái");

        filteredDailyHistory = new FilteredList<>(dailyHistoryRows, call -> true);
        Runnable applyFilter = () -> {
            String keyword = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            String statusChoice = statusFilter.getValue();
            filteredDailyHistory.setPredicate(call -> {
                if (statusChoice != null && !"Tất cả trạng thái".equals(statusChoice)) {
                    if (!UiFormatters.statusText(call.getStatus()).equals(statusChoice)) return false;
                }
                if (keyword.isEmpty()) return true;
                String customer = call.getUser().getName().toLowerCase(Locale.ROOT);
                String phone = call.getUser().getPhoneNumber().toLowerCase(Locale.ROOT);
                String staffId = call.getStaff() == null ? "" : call.getStaff().getId().toLowerCase(Locale.ROOT);
                return customer.contains(keyword) || phone.contains(keyword) || staffId.contains(keyword);
            });
            updateDaySummaryLabel();
        };
        searchField.textProperty().addListener((obs, o, n) -> applyFilter.run());
        statusFilter.valueProperty().addListener((obs, o, n) -> applyFilter.run());

        HBox filterBar = new HBox(10, searchField, statusFilter);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        daySummaryLabel = new Label("Chưa tải dữ liệu.");
        daySummaryLabel.getStyleClass().add("message-line");

        TableView<Call> dailyTable = UiFormatters.callTable(filteredDailyHistory, true, true, true);
        dailyTable.setPlaceholder(new Label("Không có cuộc gọi nào trong ngày này."));

        VBox rightPanel = new VBox(10, filterBar, daySummaryLabel, dailyTable);
        VBox.setVgrow(dailyTable, Priority.ALWAYS);
        HBox.setHgrow(rightPanel, Priority.ALWAYS);

        HBox split = new HBox(16, leftPanel, rightPanel);
        split.setPadding(new Insets(12));
        split.setPrefHeight(520);
        return split;
    }

    private Node createMonthlyPayrollTab() {
        YearMonth nowMonth = YearMonth.now();
        monthBox = new ComboBox<>();
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        monthBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer month) {
                return month == null ? "" : "Tháng " + month;
            }

            @Override
            public Integer fromString(String s) {
                return null;
            }
        });
        monthBox.setValue(nowMonth.getMonthValue());
        monthBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) loadMonthlyStats();
        });

        yearSpinner = new Spinner<>(2000, 2100, nowMonth.getYear());
        yearSpinner.setEditable(true);
        yearSpinner.setPrefWidth(95);
        yearSpinner.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) loadMonthlyStats();
        });

        hourlyRateField = UiFormatters.numericField("Đơn giá / giờ (VNĐ)", "50000");
        hourlyRateField.setPrefWidth(150);
        hourlyRateField.textProperty().addListener((obs, o, n) -> {
            if (monthlyStatsTable != null) monthlyStatsTable.refresh();
            updateMonthSummaryLabel();
        });

        Button reloadStats = new Button("↻  Cập nhật thống kê");
        reloadStats.getStyleClass().add("primary-button");
        reloadStats.setOnAction(event -> loadMonthlyStats());

        HBox controls = new HBox(10,
                new Label("Kỳ lương:"), monthBox, yearSpinner,
                new Label("Đơn giá/giờ (VNĐ):"), hourlyRateField,
                reloadStats);
        controls.setAlignment(Pos.CENTER_LEFT);

        monthSummaryLabel = new Label("Chọn tháng để xem tổng hợp số giờ trả lời khách của điện thoại viên.");
        monthSummaryLabel.getStyleClass().add("message-line");

        monthlyStatsTable = new TableView<>(monthlyStatsRows);
        monthlyStatsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        monthlyStatsTable.setPlaceholder(new Label("Không có dữ liệu cuộc gọi đã xử lý trong tháng này."));

        TableColumn<StaffMonthlyStats, String> idCol = new TableColumn<>("MÃ NHÂN VIÊN");
        idCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().staffId()));

        TableColumn<StaffMonthlyStats, String> nameCol = new TableColumn<>("ĐIỆN THOẠI VIÊN");
        nameCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().staffName()));

        TableColumn<StaffMonthlyStats, String> countCol = new TableColumn<>("SỐ CUỘC GỌI");
        countCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(String.valueOf(cell.getValue().callCount())));

        TableColumn<StaffMonthlyStats, String> durationCol = new TableColumn<>("TỔNG THỜI GIAN TRẢ LỜI");
        durationCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                UiFormatters.formatTotalDuration(cell.getValue().totalDuration())));

        TableColumn<StaffMonthlyStats, String> hoursCol = new TableColumn<>("SỐ GIỜ QUY ĐỔI");
        hoursCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                String.format(Locale.ROOT, "%.2f giờ", cell.getValue().totalHours())));

        TableColumn<StaffMonthlyStats, String> salaryCol = new TableColumn<>("LƯƠNG DỰ KIẾN");
        salaryCol.setCellValueFactory(cell -> {
            long salary = Math.round(cell.getValue().totalHours() * parseHourlyRate());
            return new ReadOnlyStringWrapper(UiFormatters.CURRENCY_VN.format(salary) + " VNĐ");
        });

        monthlyStatsTable.getColumns().addAll(idCol, nameCol, countCol, durationCol, hoursCol, salaryCol);

        VBox box = new VBox(12, controls, monthSummaryLabel, monthlyStatsTable);
        VBox.setVgrow(monthlyStatsTable, Priority.ALWAYS);
        box.setPadding(new Insets(12));
        box.setPrefHeight(520);
        return box;
    }

    private void loadHistoryForDate(LocalDate date) {
        Task<List<Call>> task = new Task<>() {
            @Override
            protected List<Call> call() throws Exception {
                return callManager.getHistoryByDate(date);
            }
        };
        task.setOnSucceeded(event -> {
            dailyHistoryRows.setAll(task.getValue());
            updateDaySummaryLabel();
        });
        task.setOnFailed(event -> UiFormatters.showError("Không thể đọc tệp " + callManager.getHistoryFileName(date)
                + ": " + task.getException().getMessage()));
        UiFormatters.runBackground(task);
    }

    private YearMonth selectedYearMonth() {
        if (monthBox == null || yearSpinner == null
                || monthBox.getValue() == null || yearSpinner.getValue() == null) {
            return null;
        }
        return YearMonth.of(yearSpinner.getValue(), monthBox.getValue());
    }

    private void loadMonthlyStats() {
        YearMonth month = selectedYearMonth();
        if (month == null) return;
        Task<List<StaffMonthlyStats>> task = new Task<>() {
            @Override
            protected List<StaffMonthlyStats> call() throws Exception {
                return callManager.getMonthlyStaffStats(month);
            }
        };
        task.setOnSucceeded(event -> {
            monthlyStatsRows.setAll(task.getValue());
            updateMonthSummaryLabel();
        });
        task.setOnFailed(event -> UiFormatters.showError("Không thể tổng hợp dữ liệu tháng "
                + UiFormatters.MONTH_VN.format(month) + ": " + task.getException().getMessage()));
        UiFormatters.runBackground(task);
    }

    private void updateDaySummaryLabel() {
        if (daySummaryLabel == null || filteredDailyHistory == null) return;
        LocalDate date = historyDatePicker == null ? LocalDate.now() : historyDatePicker.getValue();
        String fileLabel = date == null ? "—" : callManager.getHistoryFileName(date);
        int total = filteredDailyHistory.size();
        long completed = filteredDailyHistory.stream().filter(c -> c.getStatus() == CallStatus.COMPLETED).count();
        long failed = filteredDailyHistory.stream()
                .filter(c -> c.getStatus() == CallStatus.CANCELLED || c.getStatus() == CallStatus.REJECTED)
                .count();
        daySummaryLabel.setText(String.format("Tệp %s  ·  Hiển thị %d cuộc gọi (Hoàn thành: %d, Hủy/Từ chối: %d)",
                fileLabel, total, completed, failed));
    }

    private void updateMonthSummaryLabel() {
        YearMonth selectedMonth = selectedYearMonth();
        if (monthSummaryLabel == null || selectedMonth == null) return;
        int staffCount = monthlyStatsRows.size();
        int totalCalls = monthlyStatsRows.stream().mapToInt(StaffMonthlyStats::callCount).sum();
        Duration totalDuration = monthlyStatsRows.stream()
                .map(StaffMonthlyStats::totalDuration)
                .reduce(Duration.ZERO, Duration::plus);
        double totalHours = totalDuration.toMillis() / 3_600_000.0;
        long totalSalary = Math.round(totalHours * parseHourlyRate());
        monthSummaryLabel.setText(String.format(Locale.ROOT,
                "Tháng %s  ·  %d nhân viên  ·  %d cuộc gọi  ·  Tổng thời lượng: %s (%.2f giờ)  ·  Tổng quỹ lương: %s VNĐ",
                UiFormatters.MONTH_VN.format(selectedMonth), staffCount, totalCalls,
                UiFormatters.formatTotalDuration(totalDuration), totalHours,
                UiFormatters.CURRENCY_VN.format(totalSalary)));
    }

    private long parseHourlyRate() {
        if (hourlyRateField == null || hourlyRateField.getText().isBlank()) return 0;
        try {
            return Long.parseLong(hourlyRateField.getText());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
