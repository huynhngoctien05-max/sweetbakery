package com.example.sweetbakery.report;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Controller
@RequiredArgsConstructor
public class Reports {
  final EntityManager db;

  record Summary(
      BigDecimal revenue,
      BigDecimal previous,
      long available,
      long expiring,
      long pendingFeedback,
      long received,
      long damaged) {}

  LocalDate bucket(LocalDate d, String period) {
    return switch (period) {
      case "week" -> d.with(java.time.DayOfWeek.MONDAY);
      case "month" -> d.withDayOfMonth(1);
      case "year" -> d.withDayOfYear(1);
      default -> d;
    };
  }

  List<Object[]> rows(String jpql, LocalDate from, LocalDate until) {
    return db.createQuery(jpql, Object[].class)
        .setParameter("a", from.atStartOfDay())
        .setParameter("b", until.atStartOfDay())
        .getResultList();
  }

  @GetMapping("/admin/report")
  String view(
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(defaultValue = "day") String period,
      Model m) {
    LocalDate now = LocalDate.now();
    if (from == null) from = now.withDayOfMonth(1);
    if (to == null) to = now;
    if (!Set.of("day", "week", "month", "year").contains(period))
      throw new IllegalArgumentException("Kỳ báo cáo không hợp lệ");
    if (from.isAfter(to) || from.plusYears(20).isBefore(to))
      throw new IllegalArgumentException("Chọn khoảng tối đa 20 năm");
    var until = to.plusDays(1);
    m.addAttribute("from", from);
    m.addAttribute("to", to);
    m.addAttribute("period", period);
    var chart = new TreeMap<String, BigDecimal>();
    for (var d = from; d.isBefore(until); d = d.plusDays(1))
      chart.put(bucket(d, period).toString(), BigDecimal.ZERO);
    String paid =
        " from DonHang d where d.trangThai='Hoàn thành' and d.completed>=:a and d.completed<:b";
    for (var row : rows("select d.completed,d.tongTien" + paid, from, until))
      chart.merge(
          bucket(((LocalDateTime) row[0]).toLocalDate(), period).toString(),
          (BigDecimal) row[1],
          BigDecimal::add);
    m.addAttribute("labels", chart.keySet());
    m.addAttribute("values", chart.values());
    m.addAttribute("total", chart.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    m.addAttribute(
        "states",
        rows(
            "select d.trangThai,count(d) from DonHang d where d.ngayDat>=:a and d.ngayDat<:b group"
                + " by d.trangThai",
            from,
            until));
    m.addAttribute(
        "top",
        rows(
                "select d.khachHang.hoTen,sum(d.tongTien)"
                    + paid
                    + " group by d.khachHang.id,d.khachHang.hoTen order by sum(d.tongTien) desc",
                from,
                until)
            .stream()
            .limit(10)
            .toList());
    m.addAttribute(
        "birthdays",
        db.createQuery("from KhachHang where month(birthday)=:month", KhachHang.class)
            .setParameter("month", to.getMonthValue())
            .getResultList());
    m.addAttribute(
        "fresh",
        db.createQuery(
                "select count(k) from KhachHang k where ngayTao>=:a and ngayTao<:b", Long.class)
            .setParameter("a", from.atStartOfDay())
            .setParameter("b", until.atStartOfDay())
            .getSingleResult());
    m.addAttribute(
        "sales",
        rows(
            "select p.ten,sum(case when d.completed>=:a and d.completed<:b and d.trangThai='Hoàn"
                + " thành' then s.qty else 0 end) from SanPham p left join Lot l on l.cake=p left"
                + " join SaleLine s on s.lot=l left join s.purchase d group by p.id,p.ten order by"
                + " 2 desc",
            from,
            until));
    m.addAttribute(
        "inventory",
        db.createQuery(
                "select m.lot.cake.danhMuc,m.lot.cake.ten,sum(m.delta) from Movement m where"
                    + " m.voucher.stamp<:b group by"
                    + " m.lot.cake.danhMuc,m.lot.cake.id,m.lot.cake.ten",
                Object[].class)
            .setParameter("b", until.atStartOfDay())
            .getResultList());
    m.addAttribute(
        "costs",
        rows(
            "select m.voucher.reason,sum(abs(m.delta)),sum(abs(m.delta)*m.lot.cost) from Movement m"
                + " where m.voucher.stamp>=:a and m.voucher.stamp<:b group by m.voucher.reason",
            from,
            until));
    return "report";
  }

  BigDecimal revenue(LocalDate from, LocalDate until) {
    return Optional.ofNullable(
            db.createQuery(
                    "select sum(d.tongTien) from DonHang d where d.trangThai='Hoàn thành' and"
                        + " d.completed>=:a and d.completed<:b",
                    BigDecimal.class)
                .setParameter("a", from.atStartOfDay())
                .setParameter("b", until.atStartOfDay())
                .getSingleResult())
        .orElse(BigDecimal.ZERO);
  }

  @org.springframework.beans.factory.annotation.Value("${stock.days:3}")
  int days;

  Summary summary() {
    var today = LocalDate.now();
    var end = today.plusDays(1);
    long available = 0, expiring = 0, received = 0, damaged = 0;
    for (var l : db.createQuery("from Lot", Lot.class).getResultList()) {
      if (!l.cake.isConHang()) continue;
      available += l.available();
      if (!l.expiry.isAfter(today.plusDays(days))) expiring += l.available();
    }
    for (var r :
        rows(
            "select v.reason,sum(abs(m.delta)) from Movement m join m.voucher v where v.stamp>=:a"
                + " and v.stamp<:b group by v.reason",
            end.minusDays(30),
            end)) {
      if (r[0].equals("Nhập")) received += (long) r[1];
      if (Set.of("Hư hỏng", "Tiêu hủy").contains(r[0])) damaged += (long) r[1];
    }
    return new Summary(
        revenue(end.minusDays(30), end),
        revenue(end.minusDays(60), end.minusDays(30)),
        available,
        expiring,
        db.createQuery("select count(f) from Feedback f where approved=false", Long.class)
            .getSingleResult(),
        received,
        damaged);
  }

  private Instant next = Instant.MIN;

  @PostMapping(value = "/admin/ai", produces = "text/plain;charset=UTF-8")
  @ResponseBody
  String suggest(@RequestParam(required = false) Long review) {
    return analyze(System.getenv("OPENAI_API_KEY"), "https://api.openai.com", review);
  }

  public String analyze(String key, String base) {
    return analyze(key, base, null);
  }

  record ReviewSignals(
      int length, long links, long digits, long repeatedMessages, long punctuation) {}

  private ReviewSignals signals(long id) {
    var row = db.find(Feedback.class, id);
    if (row == null) throw new IllegalArgumentException("Phản hồi không tồn tại");
    String text = row.message;
    long copies =
        db.createQuery("select count(f) from Feedback f where f.message=:body", Long.class)
            .setParameter("body", text)
            .getSingleResult();
    return new ReviewSignals(
        text.length(),
        java.util.regex.Pattern.compile(
                "https?://|www[.]", java.util.regex.Pattern.CASE_INSENSITIVE)
            .matcher(text)
            .results()
            .count(),
        text.codePoints().filter(Character::isDigit).count(),
        copies,
        text.codePoints().filter(c -> c == '!' || c == '?').count());
  }

  public String analyze(String key, String base, Long review) {
    if (key == null || key.isBlank())
      return "Chưa cấu hình OPENAI_API_KEY. Báo cáo SQL vẫn hoạt động.";
    synchronized (this) {
      if (next.isAfter(Instant.now())) return "Chờ một phút trước khi gọi lại.";
      next = Instant.now().plusSeconds(60);
    }
    try {
      var api = OpenAiApi.builder().baseUrl(base).apiKey(key).build();
      var model =
          OpenAiChatModel.builder()
              .openAiApi(api)
              .defaultOptions(
                  org.springframework.ai.openai.OpenAiChatOptions.builder()
                      .model("gpt-4o-mini")
                      .maxTokens(600)
                      .build())
              .build();
      return ChatClient.create(model)
          .prompt()
          .system(
              review != null
                  ? "Dựa duy nhất vào số liệu tổng hợp của một phản hồi, gợi ý bằng tiếng Việt mức"
                        + " cần kiểm tra spam và lý do. Không kết luận chắc chắn, quản trị viên"
                        + " quyết định."
                  : "Tư vấn SweetBakery bằng tiếng Việt. So sánh doanh thu 30 ngày với 30 ngày"
                        + " trước, phát hiện bất thường, đề xuất nhập và chỉ khuyến mãi bánh còn"
                        + " hạn. Gợi ý danh mục, mẫu mô tả bánh, mẫu chăm sóc khách, tiêu chí duyệt"
                        + " spam thủ công. Không suy diễn dữ liệu cá nhân, sản phẩm hay hạn dùng.")
          .user(review == null ? summary().toString() : signals(review).toString())
          .call()
          .content();
    } catch (RuntimeException e) {
      return "Không thể kết nối AI. Kiểm tra cấu hình hoặc hạn mức.";
    }
  }
}
