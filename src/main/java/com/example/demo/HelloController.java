package com.example.demo;

import com.example.demo.model.Call;
import com.example.demo.model.Staff;
import com.example.demo.model.User;
import com.example.demo.service.CallManager;
import com.example.demo.service.CsvCallHistoryRepository;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

public class HelloController {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML private BorderPane root;
    private final int configuredQueueCapacity;
    private final int initialStaffCount;
    private CallManager callManager;
    private final ObservableList<Call> waitingRows = FXCollections.observableArrayList();
    private final ObservableList<Call> activeRows = FXCollections.observableArrayList();
    private final ObservableList<Call> historyRows = FXCollections.observableArrayList();
    private final ObservableList<Staff> staffRows = FXCollections.observableArrayList();
    private TableView<Call> waitingTable;
    private TableView<Call> historyTable;
    private TableView<Staff> staffTable;
    private TableView<Staff> availableStaffTable;
    private ListView<Call> activeListView;
    private Label waitingCount;
    private Label activeCount;
    private Label staffCount;
    private Label message;
    private Timeline refreshTimeline;
    private Timeline countdownTimeline;
    private Timeline incomingTimeline;
    private long automaticCustomerNumber;
    private Button inputPageButton;
    private Button managePageButton;
    private Button simulationButton;
    private Node inputPage;
    private Node managementPage;

    public HelloController() { this(5, 2); }

    public HelloController(int queueCapacity, int initialStaffCount) {
        this.configuredQueueCapacity = queueCapacity;
        this.initialStaffCount = initialStaffCount;
    }

    @FXML
    private void initialize() {
        callManager = new CallManager(configuredQueueCapacity,
                new CsvCallHistoryRepository(Path.of("data", "calls")));
        for (int i = 1; i <= initialStaffCount; i++) callManager.addStaff("Điện thoại viên " + i);
        root.getStyleClass().add("app-root");
        root.setTop(createHeader());
        inputPage = createInputPage();
        managementPage = createManagementPage();
        showManagementPage();
        refreshTimeline = new Timeline(new javafx.animation.KeyFrame(Duration.seconds(1), event -> refresh()));
        refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        refreshTimeline.play();
        countdownTimeline = new Timeline(
                new javafx.animation.KeyFrame(
                        Duration.millis(100),
                        event -> {
                            if (activeListView == null) return;

                            for (Node node : activeListView.lookupAll(".list-cell")) {
                                if (node instanceof ActiveCallCell cell) {
                                    cell.updateCountdown();
                                }
                            }
                        }
                )
        );

        countdownTimeline.setCycleCount(Timeline.INDEFINITE);
        countdownTimeline.play() ;
        refresh();
    }

    private Node createHeader() {
        Label eyebrow = new Label("OPERATIONS  /  CUSTOMER CARE");
        eyebrow.getStyleClass().add("eyebrow");
        Label title = new Label("Call Center");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Theo dõi cuộc gọi, điều phối điện thoại viên và quản lý lịch sử.");
        subtitle.getStyleClass().add("subtitle");
        VBox titles = new VBox(5, eyebrow, title, subtitle);
        inputPageButton = new Button("Thêm thông tin");
        inputPageButton.getStyleClass().add("nav-button");
        inputPageButton.setOnAction(event -> showInputPage());
        managePageButton = new Button("Quản lý cuộc gọi");
        managePageButton.getStyleClass().add("nav-button");
        managePageButton.setOnAction(event -> showManagementPage());
        Label statusDot = new Label("●  ĐANG HOẠT ĐỘNG");
        statusDot.getStyleClass().add("live-status");
        HBox navigation = new HBox(8, inputPageButton, managePageButton, statusDot);
        navigation.setAlignment(Pos.CENTER_RIGHT);
        BorderPane header = new BorderPane();
        header.setLeft(titles);
        header.setRight(navigation);
        header.getStyleClass().add("header");
        return header;
    }

    private Node createInputPage() {
        VBox content = new VBox(18);
        content.getStyleClass().add("content");
        Label heading = new Label("Thêm thông tin");
        heading.getStyleClass().add("section-title");
        Label intro = new Label("Tạo cuộc gọi mới hoặc thêm điện thoại viên vào hệ thống.");
        intro.getStyleClass().add("subtitle");
        HBox forms = new HBox(16, createCallForm(), createStaffForm());
        HBox.setHgrow(forms.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(forms.getChildren().get(1), Priority.ALWAYS);
        content.getChildren().addAll(heading, intro, forms);
        Label messageHeading = new Label("TRẠNG THÁI GẦN NHẤT");
        messageHeading.getStyleClass().add("message-heading");
        message = new Label("Sẵn sàng. Hãy tạo một cuộc gọi hoặc bật mô phỏng khách đến tự động.");
        message.getStyleClass().add("message-line");
        message.setWrapText(true);
        VBox notice = new VBox(6, messageHeading, message);
        notice.getStyleClass().add("message-panel");
        content.getChildren().add(notice);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        return scroll;
    }

    private Node createManagementPage() {
        VBox content = new VBox(18);
        content.getStyleClass().add("content");
        Label heading = new Label("Quản lý cuộc gọi");
        heading.getStyleClass().add("section-title");
        Label intro = new Label("Theo dõi trạng thái theo thời gian thực · Sức chứa hàng chờ: "
                + configuredQueueCapacity + " khách.");
        intro.getStyleClass().add("subtitle");
        content.getChildren().addAll(heading, intro, createSummary(), createTables());
        VBox.setVgrow(content.getChildren().get(3), Priority.ALWAYS);
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        return scroll;
    }

    private void showInputPage() {
        root.setCenter(inputPage);
        inputPageButton.getStyleClass().add("nav-button-active");
        managePageButton.getStyleClass().remove("nav-button-active");
    }

    private void showManagementPage() {
        root.setCenter(managementPage);
        managePageButton.getStyleClass().add("nav-button-active");
        inputPageButton.getStyleClass().remove("nav-button-active");
    }

    private Node createSummary() {
        waitingCount = new Label("0");
        activeCount = new Label("0");
        staffCount = new Label("0");
        HBox cards = new HBox(12,
                summaryCard("ĐANG CHỜ", waitingCount, "Khách trong hàng đợi", "accent-amber"),
                summaryCard("ĐANG XỬ LÝ", activeCount, "Cuộc gọi đang kết nối", "accent-blue"),
                summaryCard("NHÂN VIÊN RẢNH", staffCount, "Sẵn sàng nhận cuộc gọi", "accent-green"));
        for (Node card : cards.getChildren()) HBox.setHgrow(card, Priority.ALWAYS);
        return cards;
    }

    private Node summaryCard(String label, Label number, String caption, String accent) {
        Label heading = new Label(label);
        heading.getStyleClass().add("summary-heading");
        number.getStyleClass().add("summary-number");
        Label note = new Label(caption);
        note.getStyleClass().add("summary-caption");
        VBox card = new VBox(7, heading, number, note);
        card.getStyleClass().addAll("card", "summary-card", accent);
        return card;
    }

    private Node createCallForm() {
        Label title = new Label("Tạo cuộc gọi");
        title.getStyleClass().add("section-title");
        Label hint = new Label("Tạo từng cuộc gọi hoặc chạy mô phỏng khách đến tự động.");
        hint.getStyleClass().add("form-hint");
        TextField customerName = new TextField();
        customerName.setPromptText("Tên khách hàng (không bắt buộc)");
        TextField phone = new TextField();
        phone.setPromptText("Số điện thoại");
        TextField seconds = numericField("Giây (để trống nếu kết thúc thủ công)", "");
        Button create = new Button("＋  Nhận cuộc gọi");
        create.getStyleClass().add("primary-button");
        create.setMaxWidth(Double.MAX_VALUE);
        VBox manualFields = new VBox(9, customerName, phone, seconds, create);
        create.setOnAction(event -> {
            try {
                if (phone.getText().isBlank()) throw new IllegalArgumentException("Nhập số điện thoại khách hàng.");
                java.time.Duration duration = null;
                if (!seconds.getText().isBlank()) {
                    long value = Long.parseLong(seconds.getText());
                    if (value <= 0) throw new IllegalArgumentException("Thời lượng phải lớn hơn 0 giây.");
                    duration = java.time.Duration.ofSeconds(value);
                }
                Call call = callManager.receiveCall(new User(customerName.getText(), phone.getText()), duration);
                setMessage(describeCall(call));
                customerName.clear();
                phone.clear();
                seconds.clear();
                refresh();
            } catch (IOException | IllegalArgumentException ex) {
                showError(ex.getMessage());
            }
        });

        CheckBox automaticMode = new CheckBox("Tự động tạo khách hàng đến");
        automaticMode.getStyleClass().add("auto-mode-check");
        TextField interval = numericField("Khoảng cách giữa 2 cuộc gọi (giây)", "10");
        TextField meanDuration = numericField("Thời lượng gọi trung bình (giây)", "30");
        TextField standardDeviation = numericField("Độ lệch chuẩn thời lượng (giây)", "5");
        Label distributionHint = new Label("Thời lượng mỗi cuộc gọi được lấy ngẫu nhiên theo phân phối chuẩn; giá trị nhỏ hơn 1 giây được giới hạn thành 1 giây.");
        distributionHint.getStyleClass().add("form-hint");
        Button toggleSimulation = new Button("▶  Bắt đầu mô phỏng");
        simulationButton = toggleSimulation;
        toggleSimulation.getStyleClass().add("secondary-button");
        toggleSimulation.setMaxWidth(Double.MAX_VALUE);
        VBox automaticFields = new VBox(9, interval, meanDuration, standardDeviation, distributionHint, toggleSimulation);
        automaticFields.setVisible(false);
        automaticFields.setManaged(false);
        automaticMode.selectedProperty().addListener((observable, wasSelected, selected) -> {
            if (!selected && incomingTimeline != null) stopIncomingSimulation();
            manualFields.setVisible(!selected);
            manualFields.setManaged(!selected);
            automaticFields.setVisible(selected);
            automaticFields.setManaged(selected);
        });
        toggleSimulation.setOnAction(event -> {
            if (incomingTimeline != null) {
                stopIncomingSimulation();
                setMessage("Đã dừng mô phỏng khách đến.");
                return;
            }
            try {
                long intervalSeconds = readPositiveSetting(interval, "Khoảng cách giữa 2 cuộc gọi");
                long meanSeconds = readPositiveSetting(meanDuration, "Thời lượng gọi trung bình");
                long deviationSeconds = readNonNegativeSetting(standardDeviation, "Độ lệch chuẩn");
                if (intervalSeconds > 86_400 || meanSeconds > 86_400 || deviationSeconds > 86_400)
                    throw new IllegalArgumentException("Các giá trị mô phỏng không được vượt quá 86.400 giây.");
                if (!createAutomaticCall(meanSeconds, deviationSeconds)) return;
                incomingTimeline = new Timeline(new javafx.animation.KeyFrame(
                        Duration.seconds(intervalSeconds), tick -> createAutomaticCall(meanSeconds, deviationSeconds)));
                incomingTimeline.setCycleCount(Timeline.INDEFINITE);
                incomingTimeline.play();
                toggleSimulation.setText("■  Dừng mô phỏng");
                toggleSimulation.getStyleClass().remove("secondary-button");
                toggleSimulation.getStyleClass().add("danger-button");
                setMessage("Mô phỏng đang chạy: tạo một khách ngay bây giờ, sau đó cứ mỗi " + intervalSeconds
                        + " giây tạo thêm một khách. Thời lượng gọi được lấy theo phân phối chuẩn N("
                        + meanSeconds + ", " + deviationSeconds + "²) giây. Bấm “Dừng mô phỏng” để ngừng tạo khách mới.");
            } catch (IllegalArgumentException ex) {
                showError(ex.getMessage());
            }
        });

        VBox form = new VBox(10, title, hint, automaticMode, manualFields, automaticFields);
        form.getStyleClass().add("card");
        HBox.setHgrow(form, Priority.ALWAYS);
        return form;
    }

    private static TextField numericField(String prompt, String initialValue) {
        TextField field = new TextField(initialValue);
        field.setPromptText(prompt);
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d*") ? change : null));
        return field;
    }

    private long readPositiveSetting(TextField field, String label) {
        long value = readNonNegativeSetting(field, label);
        if (value == 0) throw new IllegalArgumentException(label + " phải lớn hơn 0.");
        return value;
    }

    private long readNonNegativeSetting(TextField field, String label) {
        if (field.getText().isBlank()) throw new IllegalArgumentException("Nhập " + label.toLowerCase() + ".");
        try {
            long value = Long.parseLong(field.getText());
            if (value < 0) throw new IllegalArgumentException(label + " không được âm.");
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " vượt quá giới hạn hợp lệ.");
        }
    }

    private boolean createAutomaticCall(long meanSeconds, long deviationSeconds) {
        long sampledSeconds = Math.round(meanSeconds + ThreadLocalRandom.current().nextGaussian() * deviationSeconds);
        sampledSeconds = Math.max(1, Math.min(86_400, sampledSeconds));
        automaticCustomerNumber++;
        String customerName = String.format(java.util.Locale.ROOT, "Khách tự động %03d", automaticCustomerNumber);
        String phone = String.format(java.util.Locale.ROOT, "AUTO-%06d", automaticCustomerNumber);
        try {
            Call call = callManager.receiveCall(new User(customerName, phone), java.time.Duration.ofSeconds(sampledSeconds));
            setMessage("Khách tự động " + customerName + ": thời lượng lấy mẫu " + sampledSeconds + " giây. "
                    + describeCall(call));
            refresh();
            return true;
        } catch (IOException ex) {
            stopIncomingSimulation();
            showError("Không thể ghi nhận cuộc gọi tự động: " + ex.getMessage());
            return false;
        }
    }

    private void stopIncomingSimulation() {
        if (incomingTimeline != null) incomingTimeline.stop();
        incomingTimeline = null;
        if (simulationButton != null) {
            simulationButton.setText("▶  Bắt đầu mô phỏng");
            simulationButton.getStyleClass().remove("danger-button");
            if (!simulationButton.getStyleClass().contains("secondary-button"))
                simulationButton.getStyleClass().add("secondary-button");
        }
    }

    private Node createStaffForm() {
        Label title = new Label("Thêm điện thoại viên");
        title.getStyleClass().add("section-title");
        Label hint = new Label("Trạng thái bận là bận việc riêng, không phải đang nghe gọi.");
        hint.getStyleClass().add("form-hint");
        TextField name = new TextField();
        name.setPromptText("Tên điện thoại viên");
        Button add = new Button("＋  Thêm nhân viên");
        add.getStyleClass().add("secondary-button");
        add.setMaxWidth(Double.MAX_VALUE);
        add.setOnAction(event -> {
            try {
                Staff created = callManager.addStaff(name.getText());
                setMessage("Đã thêm điện thoại viên " + created.getName() + " · mã " + created.getId() + ".");
                name.clear();
                refresh();
            } catch (IllegalArgumentException ex) {
                showError(ex.getMessage());
            }
        });
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox form = new VBox(10, title, hint, name, spacer, add);
        form.getStyleClass().add("card");
        HBox.setHgrow(form, Priority.ALWAYS);
        return form;
    }

    private Node createTables() {
        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("data-tabs");
        waitingTable = callTable(waitingRows, false, false, false);
        activeListView = new ListView<>(activeRows);
        activeListView.setCellFactory(list -> new ActiveCallCell());
        activeListView.setPlaceholder(new Label("Chưa có cuộc gọi đang xử lý."));
        historyTable = callTable(historyRows, true, true, true);
        staffTable = staffTable();
        availableStaffTable = availableStaffTable();
        tabs.getTabs().addAll(
                tab("Hàng chờ", waitingTabContent()),
                tab("Đang xử lý", activeTabContent()),
                tab("Nhân viên chờ", availableStaffTable),
                tab("Nhân viên", staffTabContent()),
                tab("Lịch sử phiên này", historyTable));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    private Node activeTabContent() {
        VBox box = new VBox(10, activeListView);
        VBox.setVgrow(activeListView, Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }

    private Node waitingTabContent() {
        Button cancel = new Button("Hủy cuộc gọi đang chờ");
        cancel.getStyleClass().add("danger-button");
        cancel.disableProperty().bind(waitingTable.getSelectionModel().selectedItemProperty().isNull());
        cancel.setOnAction(event -> {
            Call selected = waitingTable.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            try {
                callManager.cancelCall(selected.getId());
                setMessage("Đã hủy cuộc gọi đang chờ " + shortId(selected) + ".");
                refresh();
            } catch (IOException | IllegalArgumentException ex) { showError(ex.getMessage()); }
        });
        HBox actions = new HBox(cancel);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox box = new VBox(10, actions, waitingTable);
        VBox.setVgrow(waitingTable, Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }

    private Node staffTabContent() {
        Button busy = new Button("Bận việc riêng");
        busy.getStyleClass().add("secondary-button");
        busy.disableProperty().bind(staffTable.getSelectionModel().selectedItemProperty().isNull());
        busy.setOnAction(event -> setSelectedStaffBusy(true));
        Button available = new Button("Trở lại rảnh");
        available.getStyleClass().add("primary-button");
        available.disableProperty().bind(staffTable.getSelectionModel().selectedItemProperty().isNull());
        available.setOnAction(event -> setSelectedStaffBusy(false));
        HBox actions = new HBox(8, busy, available);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox box = new VBox(10, actions, staffTable);
        VBox.setVgrow(staffTable, Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }

    private void setSelectedStaffBusy(boolean busy) {
        Staff staff = staffTable.getSelectionModel().getSelectedItem();
        if (staff == null) return;
        try {
            if (busy) callManager.setStaffBusy(staff.getId());
            else callManager.setStaffAvailable(staff.getId());
            setMessage("Đã cập nhật trạng thái việc riêng của " + staff.getName() + ".");
            refresh();
        } catch (IllegalArgumentException | IllegalStateException ex) { showError(ex.getMessage()); }
    }

    private TableView<Call> callTable(ObservableList<Call> rows, boolean includeEnd,
                                     boolean showActualDuration, boolean includeStaff) {
        TableView<Call> table = new TableView<>(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Chưa có cuộc gọi nào."));
        table.getColumns().add(callColumn("MÃ CUỘC GỌI", call -> shortId(call)));
        table.getColumns().add(callColumn("KHÁCH HÀNG", call -> call.getUser().getName().isBlank() ? "Khách" : call.getUser().getName()));
        table.getColumns().add(callColumn("SỐ ĐIỆN THOẠI", call -> call.getUser().getPhoneNumber()));
        if (includeStaff) table.getColumns().add(callColumn("NHÂN VIÊN", call -> call.getStaff() == null ? "—" : call.getStaff().getName()));
        table.getColumns().add(callColumn("TRẠNG THÁI", call -> statusText(call.getStatus())));
        table.getColumns().add(callColumn(showActualDuration ? "THỜI LƯỢNG THỰC" : "THỜI LƯỢNG HẸN",
                call -> showActualDuration ? formatDuration(call.getActualDuration())
                        : call.getCallDuration() == null ? "Thủ công" : formatDuration(call.getCallDuration())));
        table.getColumns().add(callColumn("NHẬN LÚC", call -> format(call.getReceivedTime())));
        if (showActualDuration) table.getColumns().add(callColumn("BẮT ĐẦU GỌI", call -> format(call.getStartTime())));
        if (includeEnd) table.getColumns().add(callColumn("KẾT THÚC", call -> format(call.getEndTime())));
        return table;
    }

    private TableColumn<Call, String> callColumn(String title, java.util.function.Function<Call, String> value) {
        TableColumn<Call, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }

    private TableView<Staff> staffTable() {
        TableView<Staff> table = new TableView<>(staffRows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Chưa có điện thoại viên."));
        TableColumn<Staff, String> id = new TableColumn<>("MÃ NHÂN VIÊN");
        id.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getId()));
        TableColumn<Staff, String> name = new TableColumn<>("HỌ TÊN");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getName()));
        TableColumn<Staff, String> busy = new TableColumn<>("BẬN VIỆC RIÊNG");
        busy.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().isBusy() ? "Bận" : "Rảnh"));
        TableColumn<Staff, String> onCall = new TableColumn<>("CUỘC GỌI");
        onCall.setCellValueFactory(cell -> new ReadOnlyStringWrapper(callManager.getActiveCalls().stream()
                .anyMatch(call -> call.getStaff().getId().equals(cell.getValue().getId())) ? "Đang nghe" : "—"));
        table.getColumns().addAll(id, name, busy, onCall);
        return table;
    }

    private TableView<Staff> availableStaffTable() {
        TableView<Staff> table = new TableView<>(FXCollections.observableArrayList());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Không có nhân viên rảnh đang chờ."));
        TableColumn<Staff, String> id = new TableColumn<>("MÃ NHÂN VIÊN");
        id.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getId()));
        TableColumn<Staff, String> name = new TableColumn<>("ĐIỆN THOẠI VIÊN ĐANG CHỜ");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getName()));
        table.getColumns().addAll(id, name);
        return table;
    }

    private Tab tab(String title, Node content) { return new Tab(title, content); }

    private void refresh() {
        updateRows(waitingRows, callManager.getWaitingCalls(), waitingTable);
        java.util.List<Call> latestActive = callManager.getActiveCalls();
        if (!activeRows.equals(latestActive)) activeRows.setAll(latestActive);
        else activeListView.refresh();
        updateRows(historyRows, callManager.getCallHistory(), historyTable);
        updateRows(staffRows, callManager.getStaff(), staffTable);
        availableStaffTable.getItems().setAll(callManager.getAvailableStaff());
        waitingCount.setText(String.valueOf(waitingRows.size()));
        activeCount.setText(String.valueOf(activeRows.size()));
        staffCount.setText(String.valueOf(callManager.getAvailableStaff().size()));
    }

    private static <T> void updateRows(ObservableList<T> rows, java.util.List<T> latest, TableView<T> table) {
        if (!rows.equals(latest)) rows.setAll(latest);
        else table.refresh();
    }

    private void showError(String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Không thể thực hiện");
        alert.setHeaderText("Thao tác chưa hoàn tất");
        alert.setContentText(text == null ? "Đã xảy ra lỗi." : text);
        alert.showAndWait();
    }

    private void setMessage(String text) { message.setText(text); }

    private String describeCall(Call call) {
        String customer = call.getUser().getName().isBlank()
                ? call.getUser().getPhoneNumber()
                : call.getUser().getName() + " (" + call.getUser().getPhoneNumber() + ")";
        return switch (call.getStatus()) {
            case IN_PROGRESS -> "Cuộc gọi " + shortId(call) + " của " + customer
                    + " đã được nhân viên " + call.getStaff().getName() + " (" + call.getStaff().getId() + ") tiếp nhận.";
            case WAITING -> "Cuộc gọi " + shortId(call) + " của " + customer + " đang chờ phân công. Hàng chờ hiện có "
                    + callManager.getWaitingCalls().size() + "/" + callManager.getQueueCapacity() + " khách.";
            case REJECTED -> "Cuộc gọi " + shortId(call) + " của " + customer
                    + " bị từ chối vì hàng chờ đã đầy (" + callManager.getQueueCapacity() + " khách tối đa).";
            default -> "Cuộc gọi " + shortId(call) + " · trạng thái " + call.getStatus() + ".";
        };
    }
    private static String format(java.time.LocalDateTime value) { return value == null ? "—" : TIME.format(value); }
    private static String statusText(com.example.demo.model.CallStatus status) {
        return switch (status) {
            case WAITING -> "Đang chờ";
            case IN_PROGRESS -> "Đang xử lý";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Khách đã hủy";
            case REJECTED -> "Từ chối: hàng chờ đầy";
            case INTERRUPTED -> "Dừng khi thoát ứng dụng";
        };
    }
    private static String formatDuration(java.time.Duration duration) {
        if (duration == null) return "—";
        long millis = duration.toMillis();
        if (millis < 60_000) return String.format(java.util.Locale.ROOT, "%.1f giây", millis / 1000.0);
        return (millis / 60_000) + " phút " + ((millis % 60_000) / 1000) + " giây";
    }

    private static String formatClock(java.time.Duration duration) {
        long seconds = Math.max(0, duration.toSeconds());
        return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }
    private static String shortId(Call call) { return call.getId().substring(0, Math.min(8, call.getId().length())); }

    public void shutdown() {
        if (refreshTimeline != null) refreshTimeline.stop();
        if (countdownTimeline != null) countdownTimeline.stop();
        stopIncomingSimulation();
        callManager.close();
    }

    private final class ActiveCallCell extends ListCell<Call> {
        private Call currentCall;
        private final Label customer = new Label();
        private final Label phone = new Label();
        private final Label staff = new Label();
        private final Label timer = new Label();
        private final ProgressBar progress = new ProgressBar(1);
        private final Button end = new Button("Kết thúc");
        private final Button cancel = new Button("Hủy");
        private final HBox header = new HBox(10, customer, phone);
        private final HBox timerRow = new HBox(12, progress, timer);
        private final HBox actions = new HBox(8, end, cancel);
        private final VBox card = new VBox(9, header, staff, timerRow, actions);

        private ActiveCallCell() {
            customer.getStyleClass().add("active-customer");
            phone.getStyleClass().add("active-phone");
            staff.getStyleClass().add("active-staff");
            timer.getStyleClass().add("active-timer");
            progress.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(progress, Priority.ALWAYS);
            actions.setAlignment(Pos.CENTER_RIGHT);
            end.getStyleClass().add("primary-button");
            cancel.getStyleClass().add("danger-button");
            card.getStyleClass().add("active-call-card");
            end.setOnAction(event -> finishCall(false));
            cancel.setOnAction(event -> finishCall(true));
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Call call, boolean empty) {
            super.updateItem(call, empty);

            if (empty || call == null) {
                currentCall = null;
                setGraphic(null);
                return;
            }

            currentCall = call;

            customer.setText(
                    call.getUser().getName().isBlank()
                            ? "Khách hàng"
                            : call.getUser().getName()
            );

            phone.setText(call.getUser().getPhoneNumber());

            staff.setText(
                    "Đang xử lý bởi: " +
                            (call.getStaff() == null ? "—" : call.getStaff().getName())
            );

            updateCountdown();

            setGraphic(card);
        }
        private void updateCountdown() {
            if (currentCall == null) return;

            if (currentCall.getCallDuration() == null) {
                progress.setVisible(false);
                progress.setManaged(false);

                timer.setText(
                        "Đã gọi " +
                                formatClock(currentCall.getActualDuration()) +
                                " · kết thúc thủ công"
                );

            } else {
                progress.setVisible(true);
                progress.setManaged(true);

                long target = Math.max(
                        1,
                        currentCall.getCallDuration().toMillis()
                );

                long elapsed = Math.max(
                        0,
                        currentCall.getActualDuration() == null
                                ? 0
                                : currentCall.getActualDuration().toMillis()
                );

                long remaining = Math.max(0, target - elapsed);

                progress.setProgress(
                        Math.max(0, (double) remaining / target)
                );

                timer.setText(
                        formatClock(java.time.Duration.ofMillis(remaining))
                                + " còn lại"
                );
            }
        }
        private void finishCall(boolean cancelCall) {
            if (currentCall == null) return;
            String callId = currentCall.getId();
            try {
                if (cancelCall) callManager.cancelCall(callId);
                else callManager.endCall(callId);
                setMessage("Đã " + (cancelCall ? "hủy" : "kết thúc") + " cuộc gọi "
                        + currentCall.getUser().getName() + ".");
                refresh();
            } catch (IOException | IllegalArgumentException ex) { showError(ex.getMessage()); }
        }
    }
}
