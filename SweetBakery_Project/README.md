# SweetBakery

Ứng dụng Spring Boot 3.5.6, Java 21, Thymeleaf, Spring Security, JPA và Maven. Mở thư mục `SweetBakery_Project` chứa pom.xml. Tệp index.html ở gốc repository không chạy backend.

## Chạy trong Codespaces hoặc Linux

Chọn JDK 21, kiểm tra bằng `java -version` và `javac -version`. Cài secret ADMIN_EMAIL và ADMIN_PASSWORD (ít nhất 12 ký tự, tối đa 72 byte) trong Codespaces hoặc biến môi trường shell. Dùng email mới riêng cho quản trị. Khi email đã tồn tại, bootstrap không nâng quyền hay đổi mật khẩu. Không có hai biến này, website vẫn chạy nhưng không tự tạo admin.

```bash
cd SweetBakery_Project
./mvnw clean verify
TZ=Asia/Ho_Chi_Minh ./mvnw spring-boot:run
```

Trên Windows dùng mvnw.cmd. Mở http://localhost:8080 hoặc chuyển tiếp cổng 8080 ở chế độ Private trong Codespaces. Đăng nhập tại /dang-nhap, mở /admin. Dữ liệu H2 và ảnh tải lên ở data/. Giữ thư mục này trên ổ đĩa bền vững và sao lưu riêng. Không đưa dữ liệu, secret hoặc file .env vào Git.

Cơ sở dữ liệu trống tạo 20 sản phẩm. Ảnh mẫu dùng Unsplash. Để bán bánh, thêm nhà cung cấp, nhập lô với số lượng, mã duy nhất, đơn giá VND, ngày sản xuất và hạn dùng theo nhãn thật. Không tự gán ngày hết hạn cho bánh cũ. HSD được tính đến hết ngày theo múi giờ JVM. Chỉnh STOCK_DAYS (mặc định 3) và STOCK_LOW (5) để đổi ngưỡng cảnh báo. Tác vụ 7 giờ sáng ghi log, giao dịch bán luôn kiểm tra lại. Bánh đã giao đi hoặc quá hạn khi hủy được ghi hoàn và tiêu hủy, không cộng vào tồn khả dụng. Cần xác nhận quy trình này với cửa hàng trước khi triển khai.

## MySQL 8.4

Tạo schema sweetbakery dùng utf8mb4, tài khoản sweetbakery_user riêng có quyền trên schema này. Cấu hình MYSQL_PASSWORD và SPRING_PROFILES_ACTIVE=mysql. Nếu DB ở máy khác, cấu hình SPRING_DATASOURCE_URL và SPRING_DATASOURCE_USERNAME. Mặc định dùng 127.0.0.1 cổng 3306. Với DB mới, profile dùng Hibernate update để tạo bảng. Sau khi khởi tạo, có thể đặt SPRING_JPA_HIBERNATE_DDL_AUTO=validate.

Với bản cũ cd02ba4 có ba bảng, dừng ứng dụng và sao lưu đầy đủ trước khi nâng cấp. Chạy một lần trên bản sao, đối chiếu số dòng và lịch sử đơn trước khi làm trên DB thật. Các lệnh DDL MySQL có thể tự commit. Khôi phục bản sao lưu nếu lỗi.

```bash
mysql -u sweetbakery_user -p sweetbakery < docs/mysql-upgrade.sql
SPRING_JPA_HIBERNATE_DDL_AUTO=validate SPRING_PROFILES_ACTIVE=mysql ./mvnw spring-boot:run
```

Không chạy script trên DB đã nâng cấp. Đơn cũ giữ nguyên chuỗi chi tiết và tổng tiền, không suy đoán phân bổ lô hay ngày hoàn thành. Đơn thiếu ngày hoàn thành không tính vào doanh thu theo kỳ. Danh mục giữ tên trong san_pham để tương thích, khi đổi tên hệ thống cập nhật sản phẩm trong cùng giao dịch.

## Dịch vụ tùy chọn

- SMTP dùng SPRING_MAIL_HOST, SPRING_MAIL_PORT, SPRING_MAIL_USERNAME, SPRING_MAIL_PASSWORD, MAIL_FROM. Đặt SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH và SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE theo nhà cung cấp. Mã reset qua email dùng một lần trong 15 phút. Thiếu SMTP có thông báo, đơn vẫn được lưu.
- OPENAI_API_KEY chỉ ở máy chủ. Admin bấm gợi ý tại /admin/report. Giới hạn một lần/phút trên mỗi tiến trình. Chỉ gửi số tổng hợp 30 ngày, kỳ trước, tồn khả dụng, sắp hết hạn, nhập, hao hụt và số phản hồi chờ duyệt. AI gợi ý tiêu chí spam và mẫu nội dung, không đọc văn bản đánh giá hay tự duyệt. Thiếu key vẫn xem báo cáo SQL.
- Nhập docs/SweetBakery.postman_collection.json vào Postman. Đặt email và password trong môi trường riêng, giữ cookie và chạy theo thứ tự để lấy CSRF trước đăng nhập và sau đăng nhập. API quản trị /api/categories dùng GET danh sách, GET theo id, POST, PUT và DELETE. Không xuất môi trường có mật khẩu.

Xem [ERD, đối chiếu yêu cầu, kiểm thử và vấn đáp](docs/demo.md).
