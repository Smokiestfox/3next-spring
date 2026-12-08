# 3Next Spring

Ứng dụng học backend cá nhân dựa trên bài toán của [3Next](https://github.com/L01-ShowMeProduct/3next). Sinh viên có thể gom việc từ nhiều nguồn rồi chọn việc nên làm trước dựa trên hạn nộp, độ ưu tiên và thời gian rảnh.

## Chạy demo

Yêu cầu Docker với Compose.

```sh
docker compose up -d --build
```

Mở [3Next](http://localhost:8080). Dùng `APP_PORT` để đổi cổng trên máy. PostgreSQL chạy trong mạng nội bộ Compose và lưu dữ liệu vào volume `db-data`.

1. Nhập `Nộp báo cáo ngày mai 17h; gửi slide cho nhóm` và chọn nguồn LMS.
2. Sửa tên hoặc hạn trong bản nháp, nhập 45 phút cho báo cáo và 15 phút cho slide, rồi lưu.
3. Nhập 30 phút ở mục **Nên làm tiếp**. Việc 45 phút được lọc ra. Mỗi đề xuất có lý do.
4. Đánh dấu gửi slide đã xong và xem trạng thái trong danh sách.

`docker compose down` dừng dịch vụ và giữ volume. `/actuator/health` báo tình trạng ứng dụng và database.

## Nghiệp vụ và cách triển khai

- **Ghi nhanh.** Tách theo dòng hoặc dấu chấm phẩy. Parser nhận `hôm nay`, `mai`, `ngày kia`, ngày ISO và giờ như `17h` hoặc `17:30`. Mọi bản nháp đều cho phép sửa. Ngày tương đối dựa trên múi giờ gửi từ trình duyệt.
- **Xác nhận.** Một transaction khóa hàng capture, kiểm tra draft, tạo các task đã sửa và lưu dấu vết của nội dung đã gửi. Gửi lại cùng bản xác nhận trả cùng ID task. Gửi nội dung khác sau khi capture đã được xác nhận trả HTTP 409.
- **Top 3.** Xếp các việc chưa hoàn thành theo hạn và ưu tiên, sau đó dùng deadline, thời điểm tạo và ID để phá hòa. Khi có ngân sách phút, bỏ việc biết chắc mất nhiều thời gian hơn. Việc chưa ước tính vẫn được hiện với lý do tương ứng. Hạn chỉ có ngày được tính tới hết ngày tại múi giờ của capture.
- **Dữ liệu demo.** Trình duyệt giữ mã workspace ngẫu nhiên. Mã này phân tách dữ liệu giữa các trình duyệt và đóng vai trò bearer key trong API. Dọn dữ liệu trình duyệt làm mất quyền truy cập vào workspace cũ. Bản này dùng dữ liệu mẫu, chưa có tài khoản, đồng bộ liên thiết bị hay chức năng dọn dữ liệu hết hạn.

| Method | Route | Mục đích |
| --- | --- | --- |
| POST | `/api/captures` | Tạo capture và bản nháp |
| POST | `/api/captures/{id}/confirm` | Lưu các bản nháp đã chọn và chỉnh sửa |
| GET | `/api/tasks` | Đọc công việc đã lưu |
| GET | `/api/tasks/top?minutes=30` | Lấy tối đa ba đề xuất và lý do |
| PUT | `/api/tasks/{id}/completion` | Đánh dấu hoàn thành |

API nghiệp vụ nhận header `X-Workspace` là UUID riêng của trình duyệt. Web UI và API chạy cùng origin. Java 17 và Spring Boot phục vụ cả hai. Spring JDBC làm việc với PostgreSQL và Flyway quản lý schema.

## Kiểm thử và vận hành

`mvn verify` chạy test parser và xếp hạng. Đặt `NEXT3_INTEGRATION=true` với `DB_URL`, `DB_USER`, `DB_PASSWORD` trỏ đến PostgreSQL kiểm thử để chạy thêm test transaction đồng thời và phân tách workspace. GitHub Actions khởi tạo PostgreSQL riêng và kiểm tra Docker build.

Image nhận `PORT`, `DB_URL`, `DB_USER` và `DB_PASSWORD`. Bạn cũng có thể cấp `DB_HOST`, `DB_PORT` và `DB_NAME` thay cho `DB_URL`. Compose mặc định bind app vào loopback để dùng local.

`render.yaml` định nghĩa một web service Docker và một PostgreSQL trong cùng vùng Singapore. Render cấp HTTPS cho web service, còn database chỉ mở kết nối private. [Gói miễn phí của Render](https://render.com/docs/free) giới hạn PostgreSQL trong 30 ngày, phù hợp cho demo ngắn hạn với dữ liệu mẫu.

[Mở Blueprint 3Next trên Render](https://render.com/deploy?repo=https%3A%2F%2Fgithub.com%2FSmokiestfox%2F3next-spring)
