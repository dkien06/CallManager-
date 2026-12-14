package com.example.demo.ui;

import com.example.demo.model.Call;
import com.example.demo.model.Staff;
import com.example.demo.model.User;
import com.example.demo.service.CallManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class InputPageView {
    private final CallManager callManager;
    private final Runnable onDataChanged;
    private final Node view;

    private Label message;
    private Timeline incomingTimeline;
    private Button simulationButton;
    private long automaticCustomerNumber;

    public InputPageView(CallManager callManager, Runnable onDataChanged) {
        this.callManager = callManager;
        this.onDataChanged = onDataChanged;
        this.view = buildView();
    }

    public Node getView() {
        return view;
    }

    public void setMessage(String text) {
        if (message != null) {
            message.setText(text);
        }
    }

    public void stopSimulation() {
        if (incomingTimeline != null) incomingTimeline.stop();
        incomingTimeline = null;
        if (simulationButton != null) {
            simulationButton.setText("▶  Bắt đầu mô phỏng");
            simulationButton.getStyleClass().remove("danger-button");
            if (!simulationButton.getStyleClass().contains("secondary-button")) {
                simulationButton.getStyleClass().add("secondary-button");
            }
        }
    }

    private Node buildView() {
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

    private Node createCallForm() {
        Label title = new Label("Tạo cuộc gọi");
        title.getStyleClass().add("section-title");
        Label hint = new Label("Tạo từng cuộc gọi hoặc chạy mô phỏng khách đến tự động.");
        hint.getStyleClass().add("form-hint");

        TextField customerName = new TextField();
        customerName.setPromptText("Tên khách hàng (không bắt buộc)");
        TextField phone = new TextField();
        phone.setPromptText("Số điện thoại");
        TextField seconds = UiFormatters.numericField("Giây (để trống nếu kết thúc thủ công)", "");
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
                onDataChanged.run();
            } catch (IOException | IllegalArgumentException ex) {
                UiFormatters.showError(ex.getMessage());
            }
        });

        CheckBox automaticMode = new CheckBox("Tự động tạo khách hàng đến");
        automaticMode.getStyleClass().add("auto-mode-check");
        TextField interval = UiFormatters.numericField("Khoảng cách giữa 2 cuộc gọi (giây)", "10");
        TextField meanDuration = UiFormatters.numericField("Thời lượng gọi trung bình (giây)", "30");
        TextField standardDeviation = UiFormatters.numericField("Độ lệch chuẩn thời lượng (giây)", "5");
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
            if (!selected && incomingTimeline != null) stopSimulation();
            manualFields.setVisible(!selected);
            manualFields.setManaged(!selected);
            automaticFields.setVisible(selected);
            automaticFields.setManaged(selected);
        });
        toggleSimulation.setOnAction(event -> {
            if (incomingTimeline != null) {
                stopSimulation();
                setMessage("Đã dừng mô phỏng khách đến.");
                return;
            }
            try {
                long intervalSeconds = readPositiveSetting(interval, "Khoảng cách giữa 2 cuộc gọi");
                long meanSeconds = readPositiveSetting(meanDuration, "Thời lượng gọi trung bình");
                long deviationSeconds = readNonNegativeSetting(standardDeviation, "Độ lệch chuẩn");
                if (intervalSeconds > 86_400 || meanSeconds > 86_400 || deviationSeconds > 86_400) {
                    throw new IllegalArgumentException("Các giá trị mô phỏng không được vượt quá 86.400 giây.");
                }
                if (!createAutomaticCall(meanSeconds, deviationSeconds)) return;
                incomingTimeline = new Timeline(new KeyFrame(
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
                UiFormatters.showError(ex.getMessage());
            }
        });

        VBox form = new VBox(10, title, hint, automaticMode, manualFields, automaticFields);
        form.getStyleClass().add("card");
        HBox.setHgrow(form, Priority.ALWAYS);
        return form;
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
                onDataChanged.run();
            } catch (IllegalArgumentException ex) {
                UiFormatters.showError(ex.getMessage());
            }
        });
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox form = new VBox(10, title, hint, name, spacer, add);
        form.getStyleClass().add("card");
        HBox.setHgrow(form, Priority.ALWAYS);
        return form;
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
        String customerName = String.format(Locale.ROOT, "Khách tự động %03d", automaticCustomerNumber);
        String phone = String.format(Locale.ROOT, "AUTO-%06d", automaticCustomerNumber);
        try {
            Call call = callManager.receiveCall(new User(customerName, phone), java.time.Duration.ofSeconds(sampledSeconds));
            setMessage("Khách tự động " + customerName + ": thời lượng lấy mẫu " + sampledSeconds + " giây. "
                    + describeCall(call));
            onDataChanged.run();
            return true;
        } catch (IOException ex) {
            stopSimulation();
            UiFormatters.showError("Không thể ghi nhận cuộc gọi tự động: " + ex.getMessage());
            return false;
        }
    }

    private String describeCall(Call call) {
        String customer = call.getUser().getName().isBlank()
                ? call.getUser().getPhoneNumber()
                : call.getUser().getName() + " (" + call.getUser().getPhoneNumber() + ")";
        return switch (call.getStatus()) {
            case IN_PROGRESS -> "Cuộc gọi " + UiFormatters.shortId(call) + " của " + customer
                    + " đã được nhân viên " + call.getStaff().getName() + " (" + call.getStaff().getId() + ") tiếp nhận.";
            case WAITING -> "Cuộc gọi " + UiFormatters.shortId(call) + " của " + customer + " đang chờ phân công. Hàng chờ hiện có "
                    + callManager.getWaitingCalls().size() + "/" + callManager.getQueueCapacity() + " khách.";
            case REJECTED -> "Cuộc gọi " + UiFormatters.shortId(call) + " của " + customer
                    + " bị từ chối vì hàng chờ đã đầy (" + callManager.getQueueCapacity() + " khách tối đa).";
            default -> "Cuộc gọi " + UiFormatters.shortId(call) + " · trạng thái " + call.getStatus() + ".";
        };
    }
}
