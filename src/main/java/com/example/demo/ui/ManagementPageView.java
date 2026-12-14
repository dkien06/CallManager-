package com.example.demo.ui;

import com.example.demo.model.Call;
import com.example.demo.model.Staff;
import com.example.demo.service.CallManager;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

public class ManagementPageView {
    private final CallManager callManager;
    private final int queueCapacity;
    private final Consumer<String> onStatusMessage;
    private final Node view;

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

    public ManagementPageView(CallManager callManager, int queueCapacity, Consumer<String> onStatusMessage) {
        this.callManager = callManager;
        this.queueCapacity = queueCapacity;
        this.onStatusMessage = onStatusMessage;
        this.view = buildView();
    }

    public Node getView() {
        return view;
    }

    public void refresh() {
        UiFormatters.updateRows(waitingRows, callManager.getWaitingCalls(), waitingTable);
        List<Call> latestActive = callManager.getActiveCalls();
        if (!activeRows.equals(latestActive)) activeRows.setAll(latestActive);
        else activeListView.refresh();
        UiFormatters.updateRows(historyRows, callManager.getCallHistory(), historyTable);
        UiFormatters.updateRows(staffRows, callManager.getStaff(), staffTable);
        availableStaffTable.getItems().setAll(callManager.getAvailableStaff());
        waitingCount.setText(String.valueOf(waitingRows.size()));
        activeCount.setText(String.valueOf(activeRows.size()));
        staffCount.setText(String.valueOf(callManager.getAvailableStaff().size()));
    }

    public void updateCountdowns() {
        if (activeListView == null) return;
        for (Node node : activeListView.lookupAll(".list-cell")) {
            if (node instanceof ActiveCallCell cell) {
                cell.updateCountdown();
            }
        }
    }

    private Node buildView() {
        VBox content = new VBox(18);
        content.getStyleClass().add("content");
        Label heading = new Label("Quản lý cuộc gọi");
        heading.getStyleClass().add("section-title");
        Label intro = new Label("Theo dõi trạng thái theo thời gian thực · Sức chứa hàng chờ: "
                + queueCapacity + " khách.");
        intro.getStyleClass().add("subtitle");
        content.getChildren().addAll(heading, intro, createSummary(), createTables());
        VBox.setVgrow(content.getChildren().get(3), Priority.ALWAYS);
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        return scroll;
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

    private Node createTables() {
        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("data-tabs");
        waitingTable = UiFormatters.callTable(waitingRows, false, false, false);
        activeListView = new ListView<>(activeRows);
        activeListView.setCellFactory(list -> new ActiveCallCell());
        activeListView.setPlaceholder(new Label("Chưa có cuộc gọi đang xử lý."));
        historyTable = UiFormatters.callTable(historyRows, true, true, true);
        staffTable = createStaffTable();
        availableStaffTable = createAvailableStaffTable();
        tabs.getTabs().addAll(
                new Tab("Hàng chờ", waitingTabContent()),
                new Tab("Đang xử lý", activeTabContent()),
                new Tab("Nhân viên chờ", availableStaffTable),
                new Tab("Nhân viên", staffTabContent()),
                new Tab("Lịch sử phiên này", historyTable));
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
                onStatusMessage.accept("Đã hủy cuộc gọi đang chờ " + UiFormatters.shortId(selected) + ".");
                refresh();
            } catch (IOException | IllegalArgumentException ex) {
                UiFormatters.showError(ex.getMessage());
            }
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
            onStatusMessage.accept("Đã cập nhật trạng thái việc riêng của " + staff.getName() + ".");
            refresh();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            UiFormatters.showError(ex.getMessage());
        }
    }

    private TableView<Staff> createStaffTable() {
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

    private TableView<Staff> createAvailableStaffTable() {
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
            customer.setText(call.getUser().getName().isBlank() ? "Khách hàng" : call.getUser().getName());
            phone.setText(call.getUser().getPhoneNumber());
            staff.setText("Đang xử lý bởi: " + (call.getStaff() == null ? "—" : call.getStaff().getName()));
            updateCountdown();
            setGraphic(card);
        }

        private void updateCountdown() {
            if (currentCall == null) return;
            if (currentCall.getCallDuration() == null) {
                progress.setVisible(false);
                progress.setManaged(false);
                timer.setText("Đã gọi " + UiFormatters.formatClock(currentCall.getActualDuration()) + " · kết thúc thủ công");
            } else {
                progress.setVisible(true);
                progress.setManaged(true);
                long target = Math.max(1, currentCall.getCallDuration().toMillis());
                long elapsed = Math.max(0, currentCall.getActualDuration() == null
                        ? 0 : currentCall.getActualDuration().toMillis());
                long remaining = Math.max(0, target - elapsed);
                progress.setProgress(Math.max(0, (double) remaining / target));
                timer.setText(UiFormatters.formatClock(java.time.Duration.ofMillis(remaining)) + " còn lại");
            }
        }

        private void finishCall(boolean cancelCall) {
            if (currentCall == null) return;
            String callId = currentCall.getId();
            try {
                if (cancelCall) callManager.cancelCall(callId);
                else callManager.endCall(callId);
                onStatusMessage.accept("Đã " + (cancelCall ? "hủy" : "kết thúc") + " cuộc gọi "
                        + currentCall.getUser().getName() + ".");
                refresh();
            } catch (IOException | IllegalArgumentException ex) {
                UiFormatters.showError(ex.getMessage());
            }
        }
    }
}
