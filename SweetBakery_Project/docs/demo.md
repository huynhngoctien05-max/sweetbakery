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

## Checklist đối chiếu AGENTS.md

Đường dẫn Java tính từ src/main/java/com/example/sweetbakery. Các phương thức kiểm thử bên dưới thuộc FlowTest nếu không ghi tên lớp khác. Các yêu cầu UI được kiểm tra bổ sung bằng scripts/browser.cjs.

| Nhóm | Mã nguồn và phạm vi | Kiểm tra thực tế |
|---|---|---|
| 1. Nền tảng | pom.xml, Maven Wrapper, Java 21, Boot 3.5.6, application-mysql.properties, docs/mysql-upgrade.sql | SweetbakeryApplicationTests, IsolatedDatabase. H2 bộ nhớ và MySQL 8.4 tạm. Script nâng cấp dành riêng cho cấu trúc cũ cd02ba4, không áp dụng vào DB thật trong đợt này. |
| 2. Cửa hàng | HomeController, Availability, SanPhamService, DanhSachSanPhamController, session.html, home.html, product-detail.html | SanPhamRepositoryTest kiểm tra lọc giá, danh mục, từ khóa, sắp xếp và phân trang. Chromium mở trang chủ, danh sách, sắp theo giá, chi tiết và mua bánh. |
| 2. Giỏ và đơn | Carts, GioHangController, Stock.checkout và cancelOwn, don-hang.html | sessionCheckout, roleRevokesSessionAndCartIsPrivate, cancelOwnOnceAndExpireAfterPurchase. Chromium thay số lượng, xóa, thêm lại, xác nhận, tải PDF và hủy. |
| 2. Tài khoản | TaiKhoanController, Profile.Form, Mailer, error/403 và 404, Problems | registerResetAndLock, profileAndModeration, rejectExpiredTokenAndInvalidatePasswordSessions, smtpResetAndOrder. Chromium đăng ký, đăng nhập, sửa hồ sơ, gửi liên hệ, kiểm tra 403 và 404. |
| 3. Phân quyền | Security.chain, details, bootstrap, addInterceptors, PasswordConfig | pages kiểm tra chuyển hướng và CSRF. roleRevokesSessionAndCartIsPrivate kiểm tra thu hồi phiên và chặn tự đổi quyền. registerResetAndLock kiểm tra tài khoản khóa. |
| 3. Admin | Admin, Categories, admin.html, report.html | categoryApiAndUpload, supplierCrud, productAndImage, profileAndModeration, afterDispatchReturnAndReferencedData. Tạo, sửa, ẩn bánh, đọc PNG và từ chối tệp giả, ngăn xóa danh mục, nhà cung cấp đã dùng, duyệt rồi xóa đánh giá. |
| 4. Nhập xuất | Lot, Partner, Voucher, Movement, Stock, thuộc tính balances từ SQL trong Admin.admin | Chromium tạo nhà cung cấp, nhập lô, xuất hư hỏng. boundariesAndScheduler kiểm tra ngày tương lai, HSD sai, lô sát hạn và cảnh báo. expiredAndWaste chặn xuất âm và bán quá hạn. |
| 4. Bán và hủy | Stock, SaleLine, DonHang.transitions, Receipt | fefo kiểm tra phân bổ 2 lô hợp lệ xen kẽ 1 lô hết hạn và hoàn đúng lô. race kiểm tra 2 khách mua chiếc cuối. rollbackAcrossProductsAndRejectOversell, cancelOwnOnceAndExpireAfterPurchase, afterDispatchReturnAndReferencedData kiểm tra thiếu hàng, hủy lặp, quá hạn và hàng đã đi giao. |
| 5. Báo cáo | Reports.view, Chart.js, Invoice | reportsAcrossNewYear kiểm tra tổng từng ngày, tuần, tháng và năm từ 31/12/2023 tới 02/01/2024, loại đơn chưa hoàn thành, loại mốc 0 giờ ngày tiếp theo. sessionCheckout đối chiếu doanh thu, fefo đọc PDF tiếng Việt, mã lô, HSD và quyền. Chromium kiểm tra cả 4 kỳ có dữ liệu biểu đồ. |
| 5. AI và email | Reports.summary, signals, analyze, Mailer | aiContract chạy ChatClient với HTTP cục bộ, kiểm tra 2 loại DTO, không gửi nội dung riêng tư hoặc tự duyệt và giới hạn tần suất. categoryApiAndUpload kiểm tra thiếu key. smtpResetAndOrder nhận và đọc MIME của cả mã reset và đơn hàng qua socket SMTP cục bộ. |
| 6. Cấu trúc | 13 trang nghiệp vụ, 3 trang lỗi, fragment session, 11 entity. DonHang.lines cascade và orphanRemoval, Receipt một-một, SaleLine nhiều-một. SweetbakeryApplication tạo 20 bánh nếu kho sản phẩm trống. | Maven khởi tạo context, pages và Chromium render trang. boundariesAndScheduler xác minh đăng ký tác vụ và gọi trực tiếp, không phải chờ đến 7 giờ sáng. |
| 6. REST | CategoryApi, CategoryDto, ResponseEntity, CSRF, Security | Newman chạy docs/SweetBakery.postman_collection.json từ phiên chưa đăng nhập tới logout, bao gồm danh sách, tạo, chi tiết, cập nhật, xóa, dữ liệu rỗng, thiếu CSRF và truy vấn sau xóa. |
| 7. Đóng gói | src/test, scripts/test-mysql.sh, scripts/test-web.sh, README, tài liệu này | Chạy theo phần kiểm thử độc lập trong README. Mỗi lần thử dùng dữ liệu mới. |

### Kết quả trên bản mã e408e00 và kịch bản 41a1b30

| Lệnh | Kết quả |
|---|---|
| ./mvnw clean verify | BUILD SUCCESS, H2 21/21, không bỏ qua bài nào |
| ./scripts/test-mysql.sh | MySQL 8.4.13, 19/19 FlowTest, không bỏ qua bài nào |
| ./scripts/test-web.sh | Newman 13 yêu cầu, 16/16 điều kiện. Chromium 13 trang ở hai kích thước, thêm kiểm tra phản hồi 403 và 404 |

FlowTest nằm trong cả hai lượt Maven. Không cộng hai con số để tính số kịch bản riêng biệt.

### Giới hạn của kết quả

- Chưa xác minh kết nối SMTP thật, TLS của nhà cung cấp, khả năng thư vào hộp thư đến, chi phí hoặc chất lượng nội dung OpenAI thực tế.
- Chưa đối soát dữ liệu thật, kiểm thử tải dài hạn, lỗi mạng trong lúc ghi dữ liệu hay mọi tổ hợp bộ lọc, trình duyệt và thiết bị. Chromium kiểm tra 390 và 1366 px, có chặn tải ảnh mạng ngoài.
- Tồn cuối kỳ là số lượng vật lý. Tồn khả dụng trên Admin còn phụ thuộc trạng thái đang bán và NSX/HSD hiện tại. Đơn cũ thiếu chi tiết lô hiển thị dữ liệu văn bản gốc. Không giả lập lịch sử tồn cho các đơn đó.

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
