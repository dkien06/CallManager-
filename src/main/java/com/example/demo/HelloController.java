package com.example.demo;

import com.example.demo.service.CallManager;
import com.example.demo.service.CsvCallHistoryRepository;
import com.example.demo.ui.HistoryPageView;
import com.example.demo.ui.InputPageView;
import com.example.demo.ui.ManagementPageView;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public class HelloController {
    @FXML private BorderPane root;

    private final int configuredQueueCapacity;
    private final int initialStaffCount;
    private CallManager callManager;

    private InputPageView inputPageView;
    private ManagementPageView managementPageView;
    private HistoryPageView historyPageView;

    private Button inputPageButton;
    private Button managePageButton;
    private Button historyPageButton;

    private Timeline refreshTimeline;
    private Timeline countdownTimeline;
    private LocalDate lastObservedDate;

    public HelloController() {
        this(5, 2);
    }

    public HelloController(int queueCapacity, int initialStaffCount) {
        this.configuredQueueCapacity = queueCapacity;
        this.initialStaffCount = initialStaffCount;
    }

    @FXML
    private void initialize() {
        callManager = new CallManager(configuredQueueCapacity,
                new CsvCallHistoryRepository(Path.of("data", "calls")));
        for (int i = 1; i <= initialStaffCount; i++) {
            callManager.addStaff("Điện thoại viên " + i);
        }

        root.getStyleClass().add("app-root");
        root.setTop(createHeader());

        inputPageView = new InputPageView(callManager, this::refresh);
        managementPageView = new ManagementPageView(callManager, configuredQueueCapacity, inputPageView::setMessage);
        historyPageView = new HistoryPageView(callManager);
        lastObservedDate = LocalDate.now();

        showManagementPage();

        refreshTimeline = new Timeline(new KeyFrame(Duration.seconds(1), event -> refresh()));
        refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        refreshTimeline.play();

        countdownTimeline = new Timeline(new KeyFrame(Duration.millis(100), event -> managementPageView.updateCountdowns()));
        countdownTimeline.setCycleCount(Timeline.INDEFINITE);
        countdownTimeline.play();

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

        historyPageButton = new Button("Lịch sử & Lương");
        historyPageButton.getStyleClass().add("nav-button");
        historyPageButton.setOnAction(event -> showHistoryPage());

        Label statusDot = new Label("●  ĐANG HOẠT ĐỘNG");
        statusDot.getStyleClass().add("live-status");

        HBox navigation = new HBox(8, inputPageButton, managePageButton, historyPageButton, statusDot);
        navigation.setAlignment(Pos.CENTER_RIGHT);

        BorderPane header = new BorderPane();
        header.setLeft(titles);
        header.setRight(navigation);
        header.getStyleClass().add("header");
        return header;
    }

    private void showInputPage() {
        root.setCenter(inputPageView.getView());
        setActiveNav(inputPageButton);
    }

    private void showManagementPage() {
        root.setCenter(managementPageView.getView());
        setActiveNav(managePageButton);
    }

    private void showHistoryPage() {
        root.setCenter(historyPageView.getView());
        setActiveNav(historyPageButton);
        historyPageView.refreshAll();
    }

    private void setActiveNav(Button active) {
        for (Button button : List.of(inputPageButton, managePageButton, historyPageButton)) {
            button.getStyleClass().remove("nav-button-active");
            if (button == active && !button.getStyleClass().contains("nav-button-active")) {
                button.getStyleClass().add("nav-button-active");
            }
        }
    }

    private void refresh() {
        managementPageView.refresh();
        LocalDate today = LocalDate.now();
        if (lastObservedDate != null && !today.equals(lastObservedDate)) {
            lastObservedDate = today;
            historyPageView.updateCurrentFileBadge();
            if (root.getCenter() == historyPageView.getView()) {
                historyPageView.refreshAll();
            }
        }
    }

    public void shutdown() {
        if (refreshTimeline != null) refreshTimeline.stop();
        if (countdownTimeline != null) countdownTimeline.stop();
        if (inputPageView != null) inputPageView.stopSimulation();
        if (callManager != null) callManager.close();
    }
}
