# SweetBakery · đối chiếu đồ án

## ERD

```mermaid
erDiagram
 KHACH_HANG ||--o{ CART_ITEM : luu
 KHACH_HANG ||--o{ DON_HANG : dat
 DON_HANG ||--o| RECEIPT : phat_hanh
 DON_HANG ||--o{ SALE_LINE : gom
 LOT ||--o{ SALE_LINE : phan_bo
 PARTNER ||--o{ LOT : cung_cap
 CATEGORY ||..o{ SAN_PHAM : ten_danh_muc
 SAN_PHAM ||--o{ LOT : san_xuat
 SAN_PHAM ||..o{ CART_ITEM : cake_id
 DON_HANG o|--o{ VOUCHER : lien_quan
 VOUCHER ||--|{ MOVEMENT : chi_tiet
 LOT ||--o{ MOVEMENT : bien_dong
 KHACH_HANG ||--o{ FEEDBACK : gui
 SAN_PHAM o|--o{ FEEDBACK : danh_gia
```

Đường đứt biểu diễn liên kết logic. SaleLine lưu tên và giá tại thời điểm mua. Movement.delta dương khi nhập hoặc hoàn, âm khi bán hoặc xuất. Tồn cuối kỳ bằng tổng delta trước 0 giờ ngày kế tiếp. Báo cáo dùng tên và danh mục hiện tại của bánh.

## Checklist

Đường dẫn Java tính từ src/main/java/com/example/sweetbakery. Các phương thức kiểm thử bên dưới thuộc FlowTest nếu không ghi tên lớp khác.

| Nhóm | Hạng mục và nơi triển khai | Bằng chứng và phần cần kiểm tra thêm |
|---|---|---|
| 1 | pom.xml, .mvn/wrapper, application-mysql.properties, src/test/resources/application.properties, docs/mysql-upgrade.sql | SweetbakeryApplicationTests, chạy FlowTest trên MySQL 8.4 nâng cấp từ cấu trúc ba bảng mô phỏng với validate. Chưa chạy trên dữ liệu thật. |
| 2 | HomeController, DanhSachSanPhamController, SanPhamService, templates/home, product-detail, danh-sach-san-pham, session | SanPhamRepositoryTest kiểm tra lọc, sắp xếp, trang và ẩn sản phẩm. pages tải trang, Chromium kiểm tra chiều rộng. |
| 2 | GioHangController, Carts, Profile, TaiKhoanController, Mailer, Admin.feedback, error/403 và 404 | sessionCheckout, registerResetAndLock, pages. Cần thử SMTP thật, cập nhật hồ sơ và xác nhận giao diện lỗi. |
| 3 | config/Security, controller/Admin, Categories, admin.html | pages kiểm tra phân quyền và CSRF, categoryApiAndUpload, productAndImage, registerResetAndLock. Cần thử đủ nhánh đổi quyền, sửa/xóa nhà cung cấp và duyệt phản hồi. |
| 4 | Stock, Availability, Lot, Voucher, Movement, SaleLine, scheduler/Warnings | fefo, race, expiredAndWaste, sessionCheckout. Kiểm tra thủ công log 7 giờ và quy trình hủy sau khi giao đi. |
| 5 | report/Invoice, Reports, report.html | fefo trích chữ PDF và thử truy cập trái phép. sessionCheckout kiểm tra doanh thu hoàn thành. pages tải báo cáo. Chưa đối chiếu từng kỳ bằng bộ số liệu nhiều năm. |
| 5 | Reports.summary, analyze, service/Mailer | aiContract kiểm tra ChatClient qua HTTP giả lập, dữ liệu tổng hợp và giới hạn gọi. categoryApiAndUpload kiểm tra thiếu key khi môi trường không đặt key. Chưa kiểm tra nhà cung cấp thật. |
| 6 | model, repository, dto/CategoryDto, controller/CategoryApi, exception/Problems, Security.addInterceptors, SweetbakeryApplication | 20 sản phẩm trên DB trống, quan hệ một-một Receipt, một-nhiều DonHang.lines, nhiều-một SaleLine.lot. categoryApiAndUpload kiểm tra đủ 5 thao tác. |
| 7 | src/test, README, collection Postman, tài liệu này | Chạy ./mvnw clean verify. Postman chưa chạy trực tiếp. |

Chỉ chạy FlowTest với MySQL trên schema dùng riêng cho kiểm thử, chưa có giao dịch và được khởi tạo sẵn như README. Test ghi dữ liệu và thay đổi hạn sử dụng của lô thử nghiệm. Không để profile MySQL trỏ về DB thật khi chạy test. Đặt MYSQL_PASSWORD và URL của schema thử nghiệm trong môi trường.

```bash
./mvnw -Dtest=FlowTest -Dspring.profiles.active=mysql -Dspring.jpa.hibernate.ddl-auto=validate test
```

## Demo 6 phút

1. Phút 0–1. Đăng nhập quản trị, thêm nhà cung cấp. Nhập hai lô cho cùng bánh, mỗi lô một chiếc, chọn hai ngày hết hạn hợp lệ khác nhau trên dữ liệu mô phỏng.
2. Phút 1–2. Dùng trình duyệt riêng đăng ký khách, tìm bánh theo giá, mở chi tiết, thêm một chiếc rồi đăng nhập. Kiểm tra tài khoản khách bị từ chối ở /admin.
3. Phút 2–3. Đặt đơn, xem trạng thái và hóa đơn. Kiểm tra thông báo SMTP. Đăng xuất để xác nhận phiên bị hủy.
4. Phút 3–4. Trở lại Admin, kiểm tra sổ kho lấy lô gần hết hạn. Hủy đơn và kiểm tra hoàn đúng lô. Thử hủy lần hai.
5. Phút 4–5. Đặt đơn thứ hai, xác nhận, chuyển giao và hoàn thành. Mở báo cáo, đổi kỳ tháng và đối chiếu doanh thu với hóa đơn thứ hai.
6. Phút 5–6. Xem tồn cuối kỳ, chi phí nhập và cảnh báo. Mở gợi ý AI nếu đã cấu hình, hoặc trình bày thông báo thiếu key. Giới thiệu kiểm thử hai khách tranh chiếc cuối.

## Vấn đáp

- **Vì sao dùng FEFO?** Lô nhập sau có thể hết hạn trước. Truy vấn loại lô chưa sản xuất, quá hạn hoặc hết tồn, sau đó sắp theo HSD và id.
- **Tại sao không chỉ kiểm tra mỗi sáng?** Scheduler có thể dừng hoặc dữ liệu thay đổi sau cảnh báo. Giao dịch mua khóa và kiểm tra lại lô.
- **Điều gì xảy ra nếu thiếu một bánh?** Ngoại lệ làm rollback giao dịch. Giỏ chỉ được xóa trong giao dịch thành công.
- **Tại sao không cộng tiền lúc đặt?** Chỉ đơn hoàn thành có thời điểm completed được ghi doanh thu. Hủy không tạo doanh thu.
- **AI có quyền đổi số lượng kho không?** Không. Chỉ gửi số tổng hợp, trả văn bản để quản trị viên đánh giá.
