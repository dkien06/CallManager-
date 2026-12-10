# CALL CENTER MANAGEMENT SYSTEM
## Tài liệu phân tích và thiết kế chương trình JavaFX

### 1. Mục tiêu chương trình

Xây dựng ứng dụng mô phỏng hoạt động của một trung tâm dịch vụ khách hàng. Hệ thống quản lý các cuộc gọi đến, phân công điện thoại viên, theo dõi trạng thái cuộc gọi, lưu lịch sử và tính tổng thời gian làm việc của từng điện thoại viên để tính lương.

### 2. Thiết kế các lớp dữ liệu (Model)

#### 2.1. Class User

Đại diện cho khách hàng thực hiện cuộc gọi.

| Thuộc tính | Kiểu dữ liệu | Ý nghĩa |
|---|---|---|
| name | String | Tên khách hàng |
| phoneNumber | String | Số điện thoại |

#### 2.2. Class Staff

Đại diện cho điện thoại viên.

| Thuộc tính | Kiểu dữ liệu | Ý nghĩa |
|---|---|---|
| id | String | Mã điện thoại viên |
| name | String | Tên điện thoại viên |

#### 2.3. Class Call

Đại diện cho một cuộc gọi.

| Thuộc tính | Kiểu dữ liệu | Ý nghĩa |
|---|---|---|
| user | User | Khách hàng |
| staff | Staff | Điện thoại viên tiếp nhận |
| receivedTime | LocalDateTime | Thời gian nhận cuộc gọi |
| startTime | LocalDateTime | Thời gian bắt đầu trả lời |
| endTime | LocalDateTime | Thời gian kết thúc |
| status | CallStatus | Trạng thái cuộc gọi |

Các trạng thái của cuộc gọi:

- WAITING: Đang chờ.
- IN_PROGRESS: Đang được xử lý.
- COMPLETED: Đã hoàn thành.
- CANCELLED: Khách hàng đã hủy cuộc gọi.
- REJECTED: Cuộc gọi bị từ chối do hàng đợi đầy.

### 3. Thiết kế cấu trúc quản lý

Class CallManager chịu trách nhiệm quản lý hoạt động của trung tâm.

Bao gồm:

- callQueue: Queue<Call> – Hàng đợi các cuộc gọi đang chờ.
- staffQueue: Queue<Staff> – Hàng đợi các điện thoại viên đang rảnh.
- activeCalls: ObservableList<Call> – Danh sách các cuộc gọi đang thực thi.
- callHistory: ObservableList<Call> – Danh sách lịch sử cuộc gọi.

#### 3.1. Nguyên tắc hoạt động

**Khi có cuộc gọi đến:**

1. Kiểm tra hàng đợi điện thoại viên.
2. Nếu có điện thoại viên rảnh, lấy điện thoại viên đầu hàng đợi để tiếp nhận cuộc gọi.
3. Nếu không có điện thoại viên rảnh, đưa cuộc gọi vào cuối hàng đợi cuộc gọi.
4. Nếu hàng đợi cuộc gọi đã đầy, từ chối cuộc gọi.

**Khi một cuộc gọi kết thúc:**

1. Ghi nhận thời gian kết thúc.
2. Cập nhật trạng thái COMPLETED.
3. Xóa cuộc gọi khỏi danh sách đang thực thi.
4. Lưu thông tin vào lịch sử cuộc gọi.
5. Nếu hàng đợi cuộc gọi không rỗng, điện thoại viên tiếp nhận cuộc gọi đầu tiên.
6. Nếu hàng đợi cuộc gọi rỗng, đưa điện thoại viên vừa kết thúc cuộc gọi vào cuối hàng đợi điện thoại viên rảnh.

**Khi khách hàng hủy cuộc gọi:**

- Nếu cuộc gọi đang chờ, xóa cuộc gọi khỏi callQueue.
- Các cuộc gọi phía sau được tự động dồn lên.
- Nếu cuộc gọi đã được tiếp nhận, xử lý như một cuộc gọi đang thực thi bị hủy và giải phóng điện thoại viên.

**Khi điện thoại viên bận:**

- Xóa điện thoại viên khỏi staffQueue.
- Các điện thoại viên phía sau tự động dịch chuyển lên.
- Nếu điện thoại viên đang xử lý cuộc gọi, cần kết thúc hoặc xử lý bàn giao cuộc gọi trước khi chuyển sang trạng thái bận.

### 4. Thiết kế giao diện JavaFX

Giao diện chính gồm các khu vực:

#### 4.1. Khu vực quản lý cuộc gọi

- TextField nhập số điện thoại khách hàng.
- TextField nhập tên khách hàng (nếu cần).
- Button nhận cuộc gọi.
- TableView hiển thị các cuộc gọi đang chờ.

#### 4.2. Khu vực cuộc gọi đang thực thi

Sử dụng TableView để hiển thị:

- Số điện thoại khách hàng.
- Thời gian nhận cuộc gọi.
- Thời gian bắt đầu trả lời.
- Mã điện thoại viên.
- Trạng thái cuộc gọi.

#### 4.3. Khu vực quản lý điện thoại viên

- Thêm điện thoại viên.
- Hiển thị danh sách điện thoại viên đang rảnh.
- Cho điện thoại viên chuyển sang trạng thái bận.
- Cho điện thoại viên trở lại trạng thái rảnh.

#### 4.4. Khu vực lịch sử cuộc gọi

Hiển thị các thông tin:

- Thời gian nhận cuộc gọi.
- Số điện thoại.
- Thời gian bắt đầu trả lời.
- Thời gian kết thúc.
- Mã điện thoại viên.
- Trạng thái cuộc gọi.

### 5. Các sự kiện cần xử lý (Event Handling)

| Sự kiện | Chức năng |
|---|---|
| onReceiveCall | Tiếp nhận cuộc gọi mới |
| onEndCall | Kết thúc cuộc gọi |
| onCancelCall | Hủy cuộc gọi |
| onStaffBusy | Điện thoại viên chuyển sang trạng thái bận |
| onStaffAvailable | Điện thoại viên trở lại trạng thái rảnh |
| onAddStaff | Thêm điện thoại viên |
| onMidnight | Chuyển dữ liệu sang file ngày mới |
| onCalculateSalary | Tính tổng thời gian trả lời trong tháng |

### 6. Thiết kế lưu trữ dữ liệu

Sử dụng file CSV để lưu lịch sử cuộc gọi.

Tên file có định dạng YYMMDD.csv.

Ví dụ: 261106.csv tương ứng ngày 06/11/2026.

Các trường dữ liệu:

- receivedTime
- phoneNumber
- startTime
- endTime
- staffId
- status

Đến 0h mỗi ngày, dữ liệu của ngày hiện tại được lưu hoàn chỉnh và chuyển sang file mới tương ứng với ngày tiếp theo.

### 7. Tính lương điện thoại viên

Tổng thời gian trả lời của mỗi điện thoại viên được tính bằng tổng thời gian của tất cả các cuộc gọi đã xử lý trong tháng.

Công thức:

T = Σ (endTime - startTime)

Trong đó T là tổng thời gian trả lời của một điện thoại viên.

Có thể lưu dữ liệu tổng hợp theo tháng để phục vụ việc tính lương.

### 8. Cấu trúc project đề xuất

CallCenter/

- model/
    - User.java
    - Staff.java
    - Call.java
    - CallStatus.java
- service/
    - CallManager.java
    - FileManager.java
    - SalaryManager.java
- controller/
    - MainController.java
- view/
    - main.fxml
- Main.java
- data/
    - calls/
    - salary/

### 9. Thứ tự triển khai

1. Xây dựng các class User, Staff, Call và CallStatus.
2. Xây dựng CallManager và hai hàng đợi.
3. Xử lý các nghiệp vụ nhận, hủy và kết thúc cuộc gọi.
4. Xây dựng giao diện JavaFX.
5. Kết nối dữ liệu giữa giao diện và CallManager.
6. Xây dựng chức năng lưu trữ dữ liệu.
7. Xây dựng chức năng chuyển file lúc 0h.
8. Xây dựng chức năng thống kê thời gian và tính lương.

---

**Kết luận:** Hệ thống sử dụng hai hàng đợi Queue để quản lý cuộc gọi và điện thoại viên rảnh, kết hợp với hai danh sách để theo dõi cuộc gọi đang thực thi và lịch sử cuộc gọi. Cách thiết kế này giúp tách biệt logic nghiệp vụ và giao diện JavaFX, đồng thời đáp ứng các yêu cầu của bài toán.