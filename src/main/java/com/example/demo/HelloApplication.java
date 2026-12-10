package com.example.demo;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    private HelloController controller;

    @Override
    public void start(Stage stage) throws IOException {
        StartupSettings settings = askStartupSettings();
        if (settings == null) {
            Platform.exit();
            return;
        }
        FXMLLoader fxmlLoader = new FXMLLoader(HelloApplication.class.getResource("hello-view.fxml"));
        fxmlLoader.setControllerFactory(type -> {
            if (type == HelloController.class)
                return new HelloController(settings.maxWaitingCustomers(), settings.initialStaffCount());
            throw new IllegalArgumentException("Không hỗ trợ controller: " + type.getName());
        });
        Scene scene = new Scene(fxmlLoader.load(), 1240, 850);
        var stylesheet = HelloApplication.class.getResource("app.css");
        if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
        controller = fxmlLoader.getController();
        stage.setMinWidth(980);
        stage.setMinHeight(700);
        stage.setTitle("Call Center Management");
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> controller.shutdown());
        stage.show();
    }

    private StartupSettings askStartupSettings() {
        Dialog<StartupSettings> dialog = new Dialog<>();
        dialog.setTitle("Thiết lập Call Center");
        dialog.setHeaderText("Nhập quy mô hàng chờ và số điện thoại viên ban đầu");
        ButtonType startButton = new ButtonType("Bắt đầu");
        dialog.getDialogPane().getButtonTypes().addAll(startButton, ButtonType.CANCEL);

        Spinner<Integer> queueCapacity = new Spinner<>(0, 10_000, 5);
        queueCapacity.setEditable(true);
        Spinner<Integer> staffCount = new Spinner<>(0, 1_000, 2);
        staffCount.setEditable(true);
        queueCapacity.setPrefWidth(150);
        staffCount.setPrefWidth(150);

        GridPane form = new GridPane();
        form.setHgap(14);
        form.setVgap(14);
        form.setPadding(new Insets(14, 6, 8, 6));
        form.addRow(0, new Label("Số khách tối đa trong hàng chờ"), queueCapacity);
        form.addRow(1, new Label("Số điện thoại viên có sẵn"), staffCount);
        dialog.getDialogPane().setContent(form);
        dialog.setResultConverter(button -> button == startButton
                ? new StartupSettings(queueCapacity.getValue(), staffCount.getValue()) : null);
        return dialog.showAndWait().orElse(null);
    }

    private record StartupSettings(int maxWaitingCustomers, int initialStaffCount) { }

    @Override
    public void stop() {
        if (controller != null) controller.shutdown();
    }

    public static void main(String[] args) {
        launch();
    }
}
