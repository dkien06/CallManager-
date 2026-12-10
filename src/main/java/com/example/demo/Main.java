package com.example.demo;

import com.example.demo.model.Call;
import com.example.demo.model.User;
import com.example.demo.service.CallManager;
import com.example.demo.service.CsvCallHistoryRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/** Terminal runner for trying the call-center backend without launching JavaFX. */
public class Main {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        int defaultCapacity = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        int defaultStaffCount = args.length > 1 ? Integer.parseInt(args[1]) : 2;
        int capacity = readSetting(scanner, "Số khách tối đa trong hàng chờ", defaultCapacity);
        int staffCount = readSetting(scanner, "Số điện thoại viên ban đầu", defaultStaffCount);
        CallManager manager = new CallManager(capacity,
                new CsvCallHistoryRepository(Path.of("data", "calls")));
        for (int i = 1; i <= staffCount; i++) manager.addStaff("Điện thoại viên " + i);
        System.out.printf("Đã tạo %d điện thoại viên với mã NV001... và sức chứa hàng chờ %d khách.%n",
                staffCount, capacity);
        try (scanner; manager) {
            boolean running = true;
            while (running) {
                printMenu(capacity);
                String choice = prompt(scanner, "Chọn chức năng: ");
                try {
                    switch (choice) {
                        case "1" -> addStaff(scanner, manager);
                        case "2" -> receiveCall(scanner, manager);
                        case "3" -> finishCall(scanner, manager);
                        case "4" -> cancelCall(scanner, manager);
                        case "5" -> changeBusy(scanner, manager, true);
                        case "6" -> changeBusy(scanner, manager, false);
                        case "7" -> showStaff(manager);
                        case "8" -> showCalls("Cuộc gọi đang chờ", manager.getWaitingCalls());
                        case "9" -> showCalls("Cuộc gọi đang xử lý", manager.getActiveCalls());
                        case "10" -> showCalls("Lịch sử cuộc gọi trong phiên này", manager.getCallHistory());
                        case "0" -> running = false;
                        default -> System.out.println("Lựa chọn không hợp lệ.");
                    }
                } catch (IOException | IllegalArgumentException | IllegalStateException e) {
                    System.out.println("Lỗi: " + e.getMessage());
                }
            }
        }
        System.out.println("Đã thoát chương trình.");
    }

    private static void printMenu(int capacity) {
        System.out.println("\n=== CALL CENTER (sức chứa hàng chờ: " + capacity + ") ===");
        System.out.println("1. Thêm nhân viên");
        System.out.println("2. Nhận cuộc gọi (tạo khách hàng mới)");
        System.out.println("   Nhập thời lượng tính bằng giây; để trống nếu muốn tự kết thúc thủ công.");
        System.out.println("3. Kết thúc cuộc gọi");
        System.out.println("4. Hủy cuộc gọi");
        System.out.println("5. Đặt nhân viên bận việc riêng");
        System.out.println("6. Đặt nhân viên rảnh việc riêng");
        System.out.println("7. Xem nhân viên");
        System.out.println("8. Xem cuộc gọi đang chờ");
        System.out.println("9. Xem cuộc gọi đang xử lý");
        System.out.println("10. Xem lịch sử cuộc gọi");
        System.out.println("0. Thoát");
    }

    private static void addStaff(Scanner scanner, CallManager manager) {
        String name = prompt(scanner, "Tên nhân viên: ");
        var staff = manager.addStaff(name);
        System.out.println("Đã thêm nhân viên " + staff.getName() + " với mã tự động " + staff.getId() + ".");
    }

    private static int readSetting(Scanner scanner, String label, int defaultValue) {
        while (true) {
            String input = prompt(scanner, label + " [mặc định " + defaultValue + "]: ");
            if (input.isBlank()) return defaultValue;
            try {
                int value = Integer.parseInt(input);
                if (value >= 0) return value;
            } catch (NumberFormatException ignored) { }
            System.out.println("Vui lòng nhập số nguyên không âm.");
        }
    }

    private static void receiveCall(Scanner scanner, CallManager manager) throws IOException {
        String name = prompt(scanner, "Tên khách hàng (có thể để trống): ");
        String phone = prompt(scanner, "Số điện thoại: ");
        String durationInput = prompt(scanner, "Thời lượng gọi tự kết thúc (giây, để trống = thủ công): ");
        Duration duration = null;
        if (!durationInput.isBlank()) {
            long seconds = Long.parseLong(durationInput);
            if (seconds <= 0) throw new IllegalArgumentException("Thời lượng phải là số giây lớn hơn 0.");
            duration = Duration.ofSeconds(seconds);
        }
        Call call = manager.receiveCall(new User(name, phone), duration);
        System.out.println("Cuộc gọi " + call.getId() + " được tạo, trạng thái: " + call.getStatus());
        if (call.getStaff() != null) System.out.println("Nhân viên tiếp nhận: " + call.getStaff().getId());
        if (duration != null) System.out.println("Tự kết thúc sau " + duration.toSeconds()
                + " giây kể từ lúc nhân viên bắt đầu trả lời.");
    }

    private static void finishCall(Scanner scanner, CallManager manager) throws IOException {
        String id = prompt(scanner, "Mã cuộc gọi cần kết thúc: ");
        manager.endCall(id);
        System.out.println("Đã kết thúc cuộc gọi " + id + ".");
    }

    private static void cancelCall(Scanner scanner, CallManager manager) throws IOException {
        String id = prompt(scanner, "Mã cuộc gọi cần hủy: ");
        if (manager.cancelCall(id)) System.out.println("Đã hủy cuộc gọi " + id + ".");
        else System.out.println("Không tìm thấy cuộc gọi đang chờ/đang xử lý có mã đó.");
    }

    private static void changeBusy(Scanner scanner, CallManager manager, boolean busy) {
        String id = prompt(scanner, "Mã nhân viên: ");
        if (busy) manager.setStaffBusy(id); else manager.setStaffAvailable(id);
        System.out.println("Đã cập nhật trạng thái bận việc riêng của " + id + ".");
    }

    private static void showStaff(CallManager manager) {
        var active = manager.getActiveCalls();
        if (manager.getStaff().isEmpty()) { System.out.println("Chưa có nhân viên."); return; }
        System.out.println("Nhân viên (busy = bận việc riêng):");
        manager.getStaff().forEach(staff -> {
            boolean onCall = active.stream().anyMatch(call -> call.getStaff().getId().equals(staff.getId()));
            System.out.printf("- %s | %s | busy=%s | đang nghe=%s%n",
                    staff.getId(), staff.getName(), staff.isBusy(), onCall);
        });
    }

    private static void showCalls(String title, java.util.List<Call> calls) {
        System.out.println("\n" + title + " (" + calls.size() + "): ");
        if (calls.isEmpty()) { System.out.println("(trống)"); return; }
        for (Call call : calls) {
            System.out.printf("- id=%s | khách=%s | phone=%s | status=%s | staff=%s | nhận=%s | bắt đầu=%s | kết thúc=%s%n",
                    call.getId(), call.getUser().getName(), call.getUser().getPhoneNumber(), call.getStatus(),
                    call.getStaff() == null ? "-" : call.getStaff().getId(), format(call.getReceivedTime()),
                    format(call.getStartTime()), format(call.getEndTime()));
        }
    }

    private static String format(java.time.LocalDateTime time) { return time == null ? "-" : TIME.format(time); }
    private static String prompt(Scanner scanner, String label) {
        System.out.print(label);
        return scanner.nextLine().trim();
    }
}
