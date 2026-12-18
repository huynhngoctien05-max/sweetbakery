package com.example.sweetbakery;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class FlowTest extends IsolatedDatabase {
  @Autowired MockMvc mvc;
  @Autowired jakarta.persistence.EntityManager entityManager;
  @Autowired Stock stock;
  @Autowired KhachHangRepository users;
  @Autowired SanPhamRepository cakes;
  @Autowired org.springframework.jdbc.core.JdbcTemplate sql;
  @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
  KhachHang admin, customer;
  Long partner;
  LocalDate today = LocalDate.now();

  @BeforeEach
  void setup() {
    admin = create(true);
    customer = create(false);
    String name = UUID.randomUUID().toString();
    sql.update("insert into partner(name) values(?)", name);
    partner = sql.queryForObject("select id from partner where name=?", Long.class, name);
  }

  KhachHang create(boolean manager) {
    var u = new KhachHang();
    u.setEmail(UUID.randomUUID() + "@test.vn");
    u.manager = manager;
    u.setHoTen("Ngọc Tiên");
    u.setMatKhau(encoder.encode("TestOnly123"));
    u.setSoDienThoai("0123456789");
    return users.save(u);
  }

  long cake() {
    return cakes.findAll().getFirst().getId();
  }

  int qty(String code) {
    return sql.queryForObject("select qty from lot where code=?", Integer.class, code);
  }

  @Test
  void pages() throws Exception {
    mvc.perform(get("/thanh-toan")).andExpect(redirectedUrl("/dang-nhap"));
    mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
    mvc.perform(get("/"))
        .andExpect(
            request()
                .sessionAttribute(
                    "org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository.CSRF_TOKEN",
                    org.hamcrest.Matchers.notNullValue()));
    for (String path :
        List.of(
            "/",
            "/san-pham",
            "/san-pham/" + cake(),
            "/gio-hang",
            "/dang-nhap",
            "/dang-ky",
            "/quen-mat-khau",
            "/tai-khoan",
            "/tai-khoan/don-hang",
            "/admin",
            "/api/categories",
            "/admin/report"))
      mvc.perform(get(path).with(user(admin.getEmail()).roles("ADMIN"))).andExpect(status().isOk());
    mvc.perform(get("/admin").with(user(customer.getEmail()))).andExpect(status().isForbidden());
    mvc.perform(post("/admin/category").with(user(admin.getEmail()).roles("ADMIN")))
        .andExpect(status().isForbidden());
  }

  @Test
  void fefo() throws Exception {
    long p = cakes.findAll().get(1).getId();
    for (int i = 0; i < 3; i++)
      stock.receive(p, partner, "T" + i, today.minusDays(3), today.plusDays(3 - i), 2, 500, "test");
    sql.update("update lot set expiry=? where code='T1'", today.minusDays(1));
    assertThatThrownBy(() -> stock.checkout(customer.getId(), Map.of(p, 5), "Đường Hoa"))
        .isInstanceOf(IllegalArgumentException.class);
    var d = stock.checkout(customer.getId(), Map.of(p, 3), "Đường Hoa");
    assertThat(qty("T2")).isZero();
    assertThat(qty("T0")).isOne();
    assertThat(qty("T1")).isEqualTo(2);
    String url = "/tai-khoan/pdf/" + d.getId();
    byte[] pdf =
        mvc.perform(get(url).with(user(customer.getEmail())))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    try (var doc = org.apache.pdfbox.Loader.loadPDF(pdf)) {
      assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(doc))
          .contains("Ngọc Tiên", "HÓA ĐƠN", "Lô T2", "Lô T0", "HSD")
          .doesNotContain("Lô T1");
    }
    mvc.perform(get(url).with(user(create(false).getEmail()))).andExpect(status().isForbidden());
    stock.status(d.getId(), "Đã hủy", "test");
    assertThatThrownBy(() -> stock.status(d.getId(), "Đã hủy", "test"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(qty("T0")).isEqualTo(2);
    assertThat(qty("T2")).isEqualTo(2);
  }

  @Test
  void race() throws Exception {
    long p = cake();
    stock.receive(p, partner, "LAST", today, today, 1, 20, "test");
    try (var pool = Executors.newFixedThreadPool(2)) {
      var results = pool.invokeAll(List.of(buy(admin, p), buy(customer, p)));
      assertThat(results.get(0).get() + results.get(1).get()).isOne();
      assertThat(qty("LAST")).isZero();
    }
  }

  Callable<Integer> buy(KhachHang u, long p) {
    return () -> {
      try {
        stock.checkout(u.getId(), Map.of(p, 1), "Đường Hoa");
        return 1;
      } catch (IllegalArgumentException e) {
        return 0;
      }
    };
  }

  @Test
  void categoryApiAndUpload() throws Exception {
    var a = user(admin.getEmail()).roles("ADMIN");
    String path = "/api/categories";
    var result =
        mvc.perform(
                post(path)
                    .with(a)
                    .with(csrf())
                    .contentType("application/json")
                    .content("{\"name\":\"Test\"}"))
            .andExpect(status().isCreated())
            .andReturn();
    long id =
        new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(result.getResponse().getContentAsByteArray())
            .get("id")
            .asLong();
    mvc.perform(get(path + "/" + id).with(a)).andExpect(status().isOk());
    mvc.perform(
            put(path + "/" + id)
                .with(a)
                .with(csrf())
                .contentType("application/json")
                .content("{\"name\":\"Mới\"}"))
        .andExpect(status().isOk());
    mvc.perform(
            multipart("/admin/product")
                .file("image", new byte[] {42})
                .param("category", "" + id)
                .param("title", "Test")
                .param("price", "1000")
                .param("description", "test")
                .with(a)
                .with(csrf()))
        .andExpect(status().isBadRequest());
    mvc.perform(delete(path + "/" + id).with(a).with(csrf())).andExpect(status().isNoContent());
    mvc.perform(get(path + "/" + id).with(a)).andExpect(status().isNotFound());
    assertThat(reports.analyze("", "http://127.0.0.1")).contains("OPENAI_API_KEY");
    if (System.getenv("OPENAI_API_KEY") == null)
      mvc.perform(post("/admin/ai").with(a).with(csrf()))
          .andExpect(content().string(org.hamcrest.Matchers.containsString("OPENAI_API_KEY")));
  }

  @Test
  void sessionCheckout() throws Exception {
    var prior =
        sql.queryForObject(
            "select coalesce(sum(tong_tien),0) from don_hang where completed is not null and"
                + " trang_thai='Hoàn thành'",
            java.math.BigDecimal.class);
    long p = cakes.findAll().get(3).getId();
    stock.receive(p, partner, "BUY", today, today, 3, 22, "test");
    var session = new org.springframework.mock.web.MockHttpSession();
    mvc.perform(post("/gio-hang/them/" + p).session(session).with(csrf()))
        .andExpect(status().is3xxRedirection());
    mvc.perform(
            post("/dang-nhap")
                .param("email", customer.getEmail())
                .param("matKhau", "TestOnly123")
                .session(session)
                .with(csrf()))
        .andExpect(redirectedUrl("/"));
    mvc.perform(get("/thanh-toan").session(session)).andExpect(status().isOk());
    mvc.perform(post("/thanh-toan").session(session).param("diaChi", "123 Đường Hoa").with(csrf()))
        .andExpect(redirectedUrl("/don-hang-thanh-cong"));
    mvc.perform(get("/don-hang-thanh-cong").session(session)).andExpect(status().isOk());
    mvc.perform(get("/tai-khoan/don-hang").session(session)).andExpect(status().isOk());
    assertThat(qty("BUY")).isEqualTo(2);
    long id = (Long) session.getAttribute("donHangVuaDat");
    for (String next : List.of("Đã xác nhận", "Đang giao", "Hoàn thành"))
      stock.status(id, next, "test");
    mvc.perform(get("/admin/report").with(user(admin.getEmail()).roles("ADMIN")))
        .andExpect(model().attribute("total", prior.add(cakes.findById(p).orElseThrow().getGia())));
    mvc.perform(post("/dang-xuat").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection());
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void expiredAndWaste() {
    long p = cakes.findAll().get(4).getId();
    stock.receive(p, partner, "OLD", today.minusDays(2), today, 4, 22, "test");
    sql.update("update lot set expiry=? where code='OLD'", today.minusDays(1));
    assertThatThrownBy(() -> stock.checkout(customer.getId(), Map.of(p, 1), "Đường Hoa"))
        .isInstanceOf(IllegalArgumentException.class);
    long lot = sql.queryForObject("select id from lot where code='OLD'", Long.class);
    assertThatThrownBy(() -> stock.discard(lot, 5, "Tiêu hủy", "admin"))
        .isInstanceOf(IllegalArgumentException.class);
    stock.discard(lot, 4, "Tiêu hủy", "admin");
    assertThat(qty("OLD")).isZero();
  }

  @Autowired com.example.sweetbakery.report.Reports reports;

  @Test
  void aiContract() throws Exception {
    var server =
        com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
    var body = new java.util.concurrent.atomic.AtomicReference<String>();
    server.createContext(
        "/v1/chat/completions",
        exchange -> {
          body.set(
              new String(
                  exchange.getRequestBody().readAllBytes(),
                  java.nio.charset.StandardCharsets.UTF_8));
          byte[] json =
              """
{"id":"test","object":"chat.completion","created":123456,"model":"gpt-4o-mini","choices":[{"index":0,"message":{"role":"assistant","content":"contract-ok"},"finish_reason":"stop"}],"usage":{"prompt_tokens":10,"completion_tokens":1,"total_tokens":11}}
"""
                  .getBytes();
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, json.length);
          exchange.getResponseBody().write(json);
          exchange.close();
        });
    server.start();
    try {
      String base = "http://127.0.0.1:" + server.getAddress().getPort();
      assertThat(reports.analyze("local-test", base)).isEqualTo("contract-ok");
      assertThat(body.get())
          .contains("revenue", "available")
          .doesNotContain("@test.vn", "Ngọc Tiên", "0123456789");
      assertThat(reports.analyze("local-test", base)).contains("Chờ");
      String sensitive = "private-example@test.vn https://example.invalid/vip 0987654321";
      mvc.perform(
          post("/tai-khoan/feedback")
              .with(user(customer.getEmail()))
              .with(csrf())
              .param("message", sensitive));
      long id =
          sql.queryForObject("select id from feedback where message=?", Long.class, sensitive);
      var moderation = new com.example.sweetbakery.report.Reports(entityManager);
      assertThat(moderation.analyze("local-test", base, id)).isEqualTo("contract-ok");
      assertThat(body.get())
          .contains("ReviewSignals", "links=1", "digits=10")
          .doesNotContain("example.invalid", "@test.vn", "0987654321");
      assertThat(sql.queryForObject("select approved from feedback where id=?", Boolean.class, id))
          .isFalse();
    } finally {
      server.stop(0);
    }
  }

  @Test
  void registerResetAndLock() throws Exception {
    var email = UUID.randomUUID() + "@test.vn";
    mvc.perform(
            post("/dang-ky")
                .with(csrf())
                .param("email", email)
                .param("hoTen", "Khách Hàng")
                .param("soDienThoai", "0123456789")
                .param("matKhau", "Registration1")
                .param("xacNhanMatKhau", "Registration1"))
        .andExpect(view().name("dang-nhap"));
    var u = users.findByEmailIgnoreCase(email).orElseThrow();
    assertThat(u.admin()).isFalse();
    u.resetHash = encoder.encode("random-token");
    u.deadline = LocalDateTime.now().plusMinutes(2);
    users.save(u);
    for (int i = 0; i < 2; i++)
      mvc.perform(
              post("/reset")
                  .with(csrf())
                  .param("email", email)
                  .param("token", "random-token")
                  .param("password", "ChangeMe12"))
          .andExpect(i == 0 ? status().is3xxRedirection() : status().isBadRequest());
    mvc.perform(
            post("/admin/account")
                .with(user(admin.getEmail()).roles("ADMIN"))
                .with(csrf())
                .param("action", "lock")
                .param("id", "" + u.getId()))
        .andExpect(status().is3xxRedirection());
    mvc.perform(
            post("/dang-nhap").with(csrf()).param("email", email).param("matKhau", "ChangeMe12"))
        .andExpect(redirectedUrl("/dang-nhap?error"));
  }

  @Test
  void productAndImage() throws Exception {
    var a = user(admin.getEmail()).roles("ADMIN");
    long category = sql.queryForObject("select min(id) from category", Long.class);
    var bytes = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(5, 4, 1), "png", bytes);
    String title = "Test-" + UUID.randomUUID();
    mvc.perform(
            multipart("/admin/product")
                .file("image", bytes.toByteArray())
                .param("category", "" + category)
                .param("title", title)
                .param("price", "1000")
                .param("description", "test")
                .param("active", "true")
                .with(a)
                .with(csrf()))
        .andExpect(redirectedUrl("/admin"));
    var cake =
        cakes.findAll().stream().filter(x -> x.getTen().equals(title)).findFirst().orElseThrow();
    var file = java.nio.file.Path.of("data" + cake.getAnh());
    try {
      assertThat(javax.imageio.ImageIO.read(file.toFile()).getWidth()).isEqualTo(5);
      mvc.perform(
              post("/admin/product")
                  .param("id", "" + cake.getId())
                  .param("category", "" + category)
                  .param("title", title)
                  .param("price", "2000")
                  .param("description", "test")
                  .with(a)
                  .with(csrf()))
          .andExpect(redirectedUrl("/admin"));
      assertThat(cakes.findById(cake.getId()).orElseThrow().isConHang()).isFalse();
    } finally {
      java.nio.file.Files.deleteIfExists(file);
    }
  }

  @Autowired com.example.sweetbakery.scheduler.Warnings warnings;
  @Autowired org.springframework.scheduling.config.ScheduledTaskHolder tasks;

  @Test
  void boundariesAndScheduler() {
    long p = cakes.findAll().get(5).getId();
    assertThatThrownBy(
            () ->
                stock.receive(
                    p, partner, "FUTURE", today.plusDays(1), today.plusDays(2), 1, 0, "test"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> stock.receive(p, partner, "INVALID", today, today.minusDays(1), 1, 0, "test"))
        .isInstanceOf(IllegalArgumentException.class);
    var l = new Lot();
    l.made = today;
    l.qty = 1;
    l.expiry = today.plusDays(10);
    assertThat(warnings.warning(l)).isEqualTo("Còn ít");
    l.expiry = today;
    assertThat(l.available()).isEqualTo(1);
    assertThat(warnings.warning(l)).isEqualTo("Sắp hết hạn");
    l.expiry = today.minusDays(1);
    assertThat(warnings.warning(l)).isEqualTo("Hết hạn");
    stock.receive(p, partner, "ALERT", today, today, 1, 100, "test");
    assertThat(tasks.getScheduledTasks())
        .anyMatch(task -> task.toString().contains("Warnings.check"));
    warnings.check();
    assertThat(qty("ALERT")).isOne();
  }

  @Test
  void cancelOwnOnceAndExpireAfterPurchase() throws Exception {
    long p = cakes.findAll().get(6).getId();
    stock.receive(p, partner, "CANCEL", today.minusDays(2), today, 2, 5, "test");
    var order = stock.checkout(customer.getId(), Map.of(p, 2), "Đường Hoa");
    String path = "/tai-khoan/don-hang/" + order.getId() + "/huy";
    mvc.perform(post(path).with(user(create(false).getEmail())).with(csrf()))
        .andExpect(status().isForbidden());
    assertThat(qty("CANCEL")).isZero();
    mvc.perform(post(path).with(user(customer.getEmail())).with(csrf()))
        .andExpect(redirectedUrl("/tai-khoan/don-hang"));
    mvc.perform(post(path).with(user(customer.getEmail())).with(csrf()))
        .andExpect(status().isBadRequest());
    assertThat(qty("CANCEL")).isEqualTo(2);
    var expired = stock.checkout(customer.getId(), Map.of(p, 2), "Đường Hoa");
    sql.update("update lot set expiry=? where code='CANCEL'", today.minusDays(1));
    assertThatThrownBy(() -> stock.status(expired.getId(), "Đã xác nhận", "test"))
        .isInstanceOf(IllegalArgumentException.class);
    stock.status(expired.getId(), "Đã hủy", "test");
    assertThat(qty("CANCEL")).isZero();
    assertThat(
            sql.queryForObject(
                "select count(*) from voucher where purchase_id=? and reason='Tiêu hủy'",
                Integer.class,
                expired.getId()))
        .isOne();
  }

  @Test
  void roleRevokesSessionAndCartIsPrivate() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();
    var a = user(admin.getEmail()).roles("ADMIN");
    var u = user(customer.getEmail());
    long p = cakes.findAll().get(7).getId();
    stock.receive(p, partner, "PRIVATE", today, today, 3, 50, "test");
    mvc.perform(post("/gio-hang/them/" + p).with(u).with(csrf()).session(session))
        .andExpect(status().is3xxRedirection());
    mvc.perform(get("/gio-hang").with(user(create(false).getEmail())))
        .andExpect(model().attribute("items", org.hamcrest.Matchers.empty()));
    mvc.perform(get("/gio-hang").with(u))
        .andExpect(model().attribute("items", org.hamcrest.Matchers.hasSize(1)));
    mvc.perform(
            post("/admin/account")
                .with(a)
                .with(csrf())
                .param("id", "" + customer.getId())
                .param("action", "role"))
        .andExpect(status().is3xxRedirection());
    mvc.perform(get("/tai-khoan").session(session).with(u)).andExpect(redirectedUrl("/dang-nhap"));
    assertThat(session.isInvalid()).isTrue();
    mvc.perform(
            post("/admin/account")
                .with(a)
                .with(csrf())
                .param("id", "" + admin.getId())
                .param("action", "role"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void profileAndModeration() throws Exception {
    var u = user(customer.getEmail());
    var a = user(admin.getEmail()).roles("ADMIN");
    mvc.perform(
            post("/tai-khoan")
                .with(u)
                .with(csrf())
                .param("phone", "0987654321")
                .param("name", "Ngọc")
                .param("birthday", "2000-06-03"))
        .andExpect(status().isOk());
    assertThat(users.findById(customer.getId()).orElseThrow().birthday)
        .isEqualTo(LocalDate.of(2000, 6, 3));
    String text = UUID.randomUUID().toString();
    mvc.perform(
            post("/tai-khoan/feedback")
                .with(u)
                .with(csrf())
                .param("message", text)
                .param("product", "" + cake()))
        .andExpect(redirectedUrl("/tai-khoan"));
    long id = sql.queryForObject("select id from feedback where message=?", Long.class, text);
    mvc.perform(get("/san-pham/" + cake()))
        .andExpect(
            content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(text))));
    mvc.perform(
            post("/admin/feedback")
                .with(a)
                .with(csrf())
                .param("id", "" + id)
                .param("action", "approve"))
        .andExpect(status().is3xxRedirection());
    mvc.perform(get("/san-pham/" + cake()))
        .andExpect(content().string(org.hamcrest.Matchers.containsString(text)));
    mvc.perform(
            post("/admin/feedback")
                .with(a)
                .with(csrf())
                .param("id", "" + id)
                .param("action", "remove"))
        .andExpect(status().is3xxRedirection());
    assertThat(sql.queryForObject("select count(*) from feedback where id=?", Integer.class, id))
        .isZero();
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void reportsAcrossNewYear() throws Exception {
    long p = cakes.findAll().get(8).getId();
    stock.receive(p, partner, "PERIOD", today, today, 5, 20, "test");
    for (String time :
        List.of(
            "2023-12-31T23:59:59",
            "2024-01-01T00:00:00",
            "2024-01-02T09:30:00",
            "2024-01-03T00:00:00")) {
      var d = stock.checkout(customer.getId(), Map.of(p, 1), "Đường Hoa");
      d.setTrangThai("Hoàn thành");
      d.completed = LocalDateTime.parse(time);
    }
    stock.checkout(customer.getId(), Map.of(p, 1), "Đường Hoa");
    var price = cakes.findById(p).orElseThrow().getGia();
    for (String period : List.of("day", "week", "month", "year")) {
      var model =
          mvc.perform(
                  get("/admin/report")
                      .with(user(admin.getEmail()).roles("ADMIN"))
                      .param("from", "2023-12-31")
                      .param("to", "2024-01-02")
                      .param("period", period))
              .andExpect(status().isOk())
              .andExpect(
                  model().attribute("total", price.multiply(java.math.BigDecimal.valueOf(3))))
              .andReturn()
              .getModelAndView()
              .getModel();
      var values = new ArrayList<>((Collection<?>) model.get("values"));
      assertThat(values)
          .isEqualTo(
              period.equals("day")
                  ? List.of(price, price, price)
                  : List.of(price, price.add(price)));
    }
    mvc.perform(
            get("/admin/report")
                .with(user(admin.getEmail()).roles("ADMIN"))
                .param("from", "2024-01-02")
                .param("to", "2024-01-01"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void supplierCrud() throws Exception {
    var a = user(admin.getEmail()).roles("ADMIN");
    String path = "/admin/partner";
    mvc.perform(post(path).with(a).with(csrf()).param("name", "NCC A"))
        .andExpect(redirectedUrl("/admin"));
    long id = sql.queryForObject("select id from partner where name='NCC A'", Long.class);
    mvc.perform(post(path).with(a).with(csrf()).param("id", "" + id).param("name", "NCC B"))
        .andExpect(redirectedUrl("/admin"));
    assertThat(sql.queryForObject("select name from partner where id=?", String.class, id))
        .isEqualTo("NCC B");
    mvc.perform(
            post(path)
                .with(a)
                .with(csrf())
                .param("id", "" + id)
                .param("name", "NCC B")
                .param("remove", "true"))
        .andExpect(redirectedUrl("/admin"));
    assertThat(sql.queryForObject("select count(*) from partner where id=?", Integer.class, id))
        .isZero();
  }

  @Autowired org.springframework.mail.javamail.JavaMailSenderImpl sender;

  @Test
  void smtpResetAndOrder() throws Exception {
    try (var smtp = new java.net.ServerSocket(0, 2, java.net.InetAddress.getByName("127.0.0.1"))) {
      smtp.setSoTimeout(8000);
      int old = sender.getPort();
      sender.setPort(smtp.getLocalPort());
      try (var executor = Executors.newSingleThreadExecutor()) {
        var reset = executor.submit(() -> capture(smtp));
        mvc.perform(post("/quen-mat-khau").with(csrf()).param("email", customer.getEmail()))
            .andExpect(status().isOk());
        var message = reset.get(10, TimeUnit.SECONDS);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo(customer.getEmail());
        String token = message.getContent().toString().trim().split(": ")[1];
        mvc.perform(
                post("/reset")
                    .with(csrf())
                    .param("email", customer.getEmail())
                    .param("token", token)
                    .param("password", "AfterReset123"))
            .andExpect(redirectedUrl("/dang-nhap"));
        assertThat(
                encoder.matches(
                    "AfterReset123", users.findById(customer.getId()).orElseThrow().getMatKhau()))
            .isTrue();
        var confirmation = executor.submit(() -> capture(smtp));
        long p = cakes.findAll().get(9).getId();
        stock.receive(p, partner, "SMTP", today, today, 2, 12, "test");
        var session = new org.springframework.mock.web.MockHttpSession();
        var u = user(customer.getEmail());
        mvc.perform(post("/gio-hang/them/" + p).session(session).with(u).with(csrf()));
        mvc.perform(
                post("/thanh-toan")
                    .session(session)
                    .with(u)
                    .with(csrf())
                    .param("diaChi", "123 Đường Hoa"))
            .andExpect(redirectedUrl("/don-hang-thanh-cong"));
        var invoice = confirmation.get(10, TimeUnit.SECONDS);
        assertThat(invoice.getContent().toString())
            .contains(
                "Đơn #" + session.getAttribute("donHangVuaDat"),
                cakes.findById(p).orElseThrow().getTen());
      } finally {
        sender.setPort(old);
      }
    }
  }

  private jakarta.mail.internet.MimeMessage capture(java.net.ServerSocket server) throws Exception {
    try (var socket = server.accept()) {
      socket.setSoTimeout(5000);
      var reader =
          new java.io.BufferedReader(
              new java.io.InputStreamReader(
                  socket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
      var out = new java.io.PrintWriter(socket.getOutputStream(), true);
      out.print("220 localhost test\r\n");
      out.flush();
      StringBuilder message = new StringBuilder();
      for (String command; (command = reader.readLine()) != null; ) {
        if (command.equals("DATA")) {
          out.print("354 Send message\r\n");
          out.flush();
          String line;
          while ((line = reader.readLine()) != null && !line.equals("."))
            message.append(line).append("\r\n");
        } else if (command.equals("QUIT")) {
          out.print("221 Bye\r\n");
          out.flush();
          break;
        }
        out.print("250 OK\r\n");
        out.flush();
      }
      return new jakarta.mail.internet.MimeMessage(
          jakarta.mail.Session.getInstance(new Properties()),
          new java.io.ByteArrayInputStream(
              message.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
  }

  @Test
  void rejectExpiredTokenAndInvalidatePasswordSessions() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();
    var u = user(customer.getEmail());
    customer.resetHash = encoder.encode("expired");
    customer.deadline = LocalDateTime.now().minusMinutes(1);
    users.save(customer);
    mvc.perform(
            post("/reset")
                .with(csrf())
                .param("email", customer.getEmail())
                .param("token", "expired")
                .param("password", "ChangedTest123"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/tai-khoan")
                .with(u)
                .session(session)
                .with(csrf())
                .param("name", "Khách")
                .param("phone", "0912345678")
                .param("current", "TestOnly123")
                .param("password", "UniqueTest123"))
        .andExpect(status().isOk());
    mvc.perform(get("/tai-khoan").with(u).session(session)).andExpect(redirectedUrl("/dang-nhap"));
    assertThat(session.isInvalid()).isTrue();
    assertThat(
            encoder.matches(
                "UniqueTest123", users.findById(customer.getId()).orElseThrow().getMatKhau()))
        .isTrue();
  }

  @Test
  void afterDispatchReturnAndReferencedData() throws Exception {
    long p = cakes.findAll().get(10).getId();
    stock.receive(p, partner, "SHIP", today, today.plusDays(1), 4, 100, "test");
    var order = stock.checkout(customer.getId(), Map.of(p, 2), "Đường Hoa");
    var a = user(admin.getEmail()).roles("ADMIN");
    mvc.perform(
            post("/admin/partner")
                .with(a)
                .with(csrf())
                .param("id", "" + partner)
                .param("name", "NCC")
                .param("remove", "true"))
        .andExpect(status().isBadRequest());
    long category =
        sql.queryForObject(
            "select id from category where name=?",
            Long.class,
            cakes.findById(p).orElseThrow().getDanhMuc());
    mvc.perform(delete("/api/categories/" + category).with(a).with(csrf()))
        .andExpect(status().isConflict());
    mvc.perform(get("/tai-khoan/pdf/" + order.getId()).with(a)).andExpect(status().isOk());
    for (String next : List.of("Đã xác nhận", "Đang giao", "Đã hủy")) {
      mvc.perform(
              post("/admin/order")
                  .with(a)
                  .with(csrf())
                  .param("id", "" + order.getId())
                  .param("next", next))
          .andExpect(redirectedUrl("/admin"));
    }
    assertThat(qty("SHIP")).isEqualTo(2);
    mvc.perform(get("/admin").with(a))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Tiêu hủy")));
  }

  @Test
  void rollbackAcrossProductsAndRejectOversell() {
    long p = cakes.findAll().get(11).getId(), other = cakes.findAll().get(12).getId();
    stock.receive(p, partner, "ROLLBACK", today, today, 2, 100, "test");
    assertThatThrownBy(() -> stock.checkout(customer.getId(), Map.of(p, 1, other, 1), "Đường Hoa"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(qty("ROLLBACK")).isEqualTo(2);
    assertThat(
            sql.queryForObject(
                "select count(*) from don_hang where khach_hang_id=?",
                Integer.class,
                customer.getId()))
        .isZero();
  }
}
