# SweetBakery

Ứng dụng Spring Boot 3.5.6, Java 21, Thymeleaf, Spring Security, JPA và Maven. Mở thư mục `SweetBakery_Project` chứa pom.xml. Tệp index.html ở gốc repository không chạy backend.

## Mở lại Codespaces và chạy website

1. Vào [danh sách Codespaces](https://github.com/codespaces), tìm workspace của huynhngoctien05-max/sweetbakery và chọn **Open in browser**. Mở lại đúng Codespace cũ để dùng dữ liệu cục bộ. Nếu chưa có, vào repo, chọn nhánh sweetbakery-ai-development rồi **Code → Codespaces → Create codespace**.
2. Trong terminal, kiểm tra nhánh và thay đổi chưa lưu. Nếu có tệp chỉnh sửa, giữ chúng lại và xử lý trước khi đổi nhánh. Các lệnh sau dùng fast-forward, không reset lịch sử.

```bash
cd "$(git rev-parse --show-toplevel)"
git status -sb
git fetch origin sweetbakery-ai-development
git switch sweetbakery-ai-development
git pull --ff-only origin sweetbakery-ai-development
cd SweetBakery_Project
java -version
javac -version
./mvnw clean verify
```

Nếu lần đầu clone chỉ có main, sau bước fetch dùng `git switch -c sweetbakery-ai-development FETCH_HEAD`. Cần cả java và javac 21. Trong Codespaces có SDKMAN, dùng `sdk list java` rồi `sdk install java <mã-bản-21>` nếu máy thiếu JDK. Chạy các lệnh bên dưới tại SweetBakery_Project.

### Tạo Admin

Trong GitHub **Settings → Codespaces → Secrets**, đặt ADMIN_EMAIL, ADMIN_PASSWORD cho repository này và khởi động lại Codespace. Hoặc nhập tạm trong terminal hiện tại, tránh lưu mật khẩu vào lịch sử lệnh.

```bash
read -rp 'Email quản trị mới: ' ADMIN_EMAIL
read -rsp 'Mật khẩu quản trị: ' ADMIN_PASSWORD
echo
export ADMIN_EMAIL ADMIN_PASSWORD
```

Dùng email mới riêng, mật khẩu từ 12 ký tự đến 72 byte UTF-8. Ứng dụng không đổi mật khẩu hay tự nâng quyền của email đã đăng ký. Nếu email đã tồn tại, tạo admin bằng một email mới. Nếu thiếu biến, website vẫn mở cho khách. Admin được tạo trong DB đang dùng, vì vậy hãy chọn H2 hoặc MySQL trước khi khởi động.

### Chạy nhanh bằng H2

Trong terminal không đặt biến kết nối DB ngoài hoặc profile mysql, chạy `TZ=Asia/Ho_Chi_Minh ./mvnw spring-boot:run`. Dữ liệu ở data/sweetbakery.mv.db. Trên Windows dùng mvnw.cmd.

### Chạy MySQL 8.4 bằng Docker trong Codespaces

Chạy `docker ps -a` trước. Nếu đã có MySQL riêng, dùng lại thông số kết nối và bỏ qua phần tạo container. Chỉ thực hiện khối tạo bên dưới cho môi trường mới, cổng 3306 còn trống và chưa có volume cùng tên. Đặt MYSQL_PASSWORD trong Codespaces Secrets và lưu an toàn. Các biến khởi tạo MySQL chỉ có hiệu lực khi volume mới.

```bash
# Chỉ tạo một lần trên máy mới
: "${MYSQL_PASSWORD:?Cần cấu hình MYSQL_PASSWORD trước}"
docker run -d --name sweetbakery-mysql --restart unless-stopped \
  -p 127.0.0.1:3306:3306 -v sweetbakery-mysql-data:/var/lib/mysql \
  -e MYSQL_RANDOM_ROOT_PASSWORD=yes -e MYSQL_DATABASE=sweetbakery \
  -e MYSQL_USER=sweetbakery_user -e MYSQL_PASSWORD mysql:8.4
```

Khi mở lại Codespace đã có container, dùng `docker start sweetbakery-mysql`. Nếu dùng MySQL cài qua hệ thống, chạy `sudo service mysql start` thay cho Docker. Không chạy hai dịch vụ trên cùng cổng. Với container ở trên, kiểm tra DB rồi khởi động web.

```bash
docker exec -it sweetbakery-mysql mysql -usweetbakery_user -p sweetbakery -e 'SELECT VERSION(); SHOW TABLES;'
TZ=Asia/Ho_Chi_Minh SPRING_PROFILES_ACTIVE=mysql ./mvnw spring-boot:run
```

Lần đầu chờ MySQL sẵn sàng. Với cơ sở dữ liệu cũ, đọc phần nâng cấp trước khi chạy web. Không xóa volume hay chạy create-drop trên DB thật. Volume và data/ cần sao lưu riêng trước khi xóa hoặc rebuild Codespace.

### Truy cập

Chờ log Started SweetbakeryApplication. Trên máy cá nhân mở http://localhost:8080, trong Codespaces vào **Ports → 8080 → Open in Browser** và giữ chế độ **Private**. Không mở công khai cổng MySQL. Đăng nhập tại /dang-nhap, mở /admin. Ảnh tải lên lưu trong data/uploads. Khi mở lại Codespaces, kiểm tra lại container, biến môi trường và chạy lại lệnh khởi động web. Dừng web bằng Ctrl+C.

Cơ sở dữ liệu trống tạo 20 sản phẩm. Ảnh mẫu dùng Unsplash. Để bán bánh, thêm nhà cung cấp, nhập lô với số lượng, mã duy nhất, đơn giá VND, ngày sản xuất và hạn dùng theo nhãn thật. Không tự gán ngày hết hạn cho bánh cũ. HSD được tính đến hết ngày theo múi giờ JVM. Chỉnh STOCK_DAYS (mặc định 3) và STOCK_LOW (5) để đổi ngưỡng cảnh báo. Tác vụ 7 giờ sáng ghi log, giao dịch bán luôn kiểm tra lại. Bánh đã giao đi hoặc quá hạn khi hủy được ghi hoàn và tiêu hủy, không cộng vào tồn khả dụng. Cần xác nhận quy trình này với cửa hàng trước khi triển khai.

## Nâng cấp MySQL 8.4

Tạo schema sweetbakery dùng utf8mb4, tài khoản sweetbakery_user riêng có quyền trên schema này. Cấu hình MYSQL_PASSWORD và SPRING_PROFILES_ACTIVE=mysql. Nếu DB ở máy khác, cấu hình SPRING_DATASOURCE_URL và SPRING_DATASOURCE_USERNAME. Mặc định dùng 127.0.0.1 cổng 3306. Với DB mới, profile dùng Hibernate update để tạo bảng. Sau khi khởi tạo, có thể đặt SPRING_JPA_HIBERNATE_DDL_AUTO=validate.

Với bản cũ cd02ba4 có ba bảng, dừng ứng dụng và sao lưu đầy đủ trước khi nâng cấp. Chạy một lần trên bản sao, đối chiếu số dòng và lịch sử đơn trước khi làm trên DB thật. Các lệnh DDL MySQL có thể tự commit. Khôi phục bản sao lưu nếu lỗi.

```bash
mysql -u sweetbakery_user -p sweetbakery < docs/mysql-upgrade.sql
SPRING_JPA_HIBERNATE_DDL_AUTO=validate SPRING_PROFILES_ACTIVE=mysql ./mvnw spring-boot:run
```

Không chạy script trên DB đã nâng cấp. Đơn cũ giữ nguyên chuỗi chi tiết và tổng tiền, không suy đoán phân bổ lô hay ngày hoàn thành. Đơn thiếu ngày hoàn thành không tính vào doanh thu theo kỳ. Danh mục giữ tên trong san_pham để tương thích, khi đổi tên hệ thống cập nhật sản phẩm trong cùng giao dịch.

## Dịch vụ tùy chọn

- SMTP dùng SPRING_MAIL_HOST, SPRING_MAIL_PORT, SPRING_MAIL_USERNAME, SPRING_MAIL_PASSWORD, MAIL_FROM. Đặt SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH và SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE theo nhà cung cấp. Mã reset qua email dùng một lần trong 15 phút. Thiếu SMTP có thông báo, đơn vẫn được lưu.
- OPENAI_API_KEY chỉ ở máy chủ. Admin bấm gợi ý tại /admin/report. Giới hạn một lần/phút trên mỗi tiến trình. Chỉ gửi số tổng hợp 30 ngày, kỳ trước, tồn khả dụng, sắp hết hạn, nhập, hao hụt và số phản hồi chờ duyệt. Nút kiểm tra spam chỉ gửi độ dài, số liên kết, chữ số, dấu câu và số bản trùng. Không gửi nội dung, email hoặc id phản hồi. Admin quyết định duyệt hoặc xóa. Thiếu key vẫn xem báo cáo SQL.
- Nhập docs/SweetBakery.postman_collection.json vào Postman, dùng DB thử nghiệm riêng và xóa cookie đăng nhập trước lượt chạy. Đặt email và password trong môi trường riêng, giữ cookie và chạy theo thứ tự để lấy CSRF trước đăng nhập và sau đăng nhập. API quản trị /api/categories dùng GET danh sách, GET theo id, POST, PUT và DELETE. Không xuất môi trường có mật khẩu.

Xem [ERD, đối chiếu yêu cầu, kiểm thử và vấn đáp](docs/demo.md).

## Chạy kiểm thử độc lập

- `./mvnw clean verify` chạy H2 trong bộ nhớ. Test dùng kết nối riêng qua IsolatedDatabase, vô hiệu hóa tạo admin tự động. SMTP thử nghiệm chỉ lắng nghe loopback, Spring AI dùng HTTP mô phỏng. Không cần tài khoản thật.
- `./scripts/test-mysql.sh` cần Docker, OpenSSL và Bash. Script chạy FlowTest với profile mysql trên MySQL 8.4 tạm ở cổng tự cấp, schema và mật khẩu ngẫu nhiên. Khi kết thúc, chỉ container vừa tạo được dừng và tự xóa. Không tự đặt biến SB_TEST_*.
- Để thử giao diện và Postman, chạy khối dưới sau clean verify. Dùng Node.js 22 và Chromium. Trong Codespaces có thể cần cài thư viện hệ thống bằng `playwright install --with-deps chromium`. Có thể đặt CHROMIUM_PATH trỏ đến Chromium đã có. Kịch bản khởi chạy JAR trên cổng loopback riêng, dùng H2 tạm, chặn tải tài nguyên HTTPS bên ngoài trong Chromium. Không cần khởi động web thật.

```bash
npm install --prefix target/web-tools newman@6 playwright@1
export PATH="$PWD/target/web-tools/node_modules/.bin:$PATH"
export NODE_PATH="$PWD/target/web-tools/node_modules"
playwright install chromium
./scripts/test-web.sh
```

Thư mục target bị làm mới khi chạy clean. Chỉ chạy bộ kiểm thử web sau khi đóng gói xong. Không dùng script browser.cjs riêng trên website đang phục vụ khách.

## Cấu trúc dự án

| Vị trí | Trách nhiệm |
|---|---|
| src/main/java/com/example/sweetbakery/config | SecurityFilterChain, BCrypt, interceptor kiểm tra phiên, quản lý quyền |
| controller, dto, exception | MVC, REST, dữ liệu vào/ra và xử lý lỗi |
| model, repository, service | Entity JPA, truy vấn, giỏ hàng, giao dịch kho và email |
| report, scheduler | Báo cáo, PDF, Spring AI và tác vụ cảnh báo |
| src/main/resources/templates, static | Giao diện Thymeleaf, fragment, CSS. Bootstrap và Chart.js được đóng gói bằng WebJars |
| src/test, scripts, docs | Kiểm thử, kịch bản, migration, Postman, ERD và hướng dẫn demo |
