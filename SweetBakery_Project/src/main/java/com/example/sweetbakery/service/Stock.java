package com.example.sweetbakery.service;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Service
@Transactional
@RequiredArgsConstructor
public class Stock {
  final EntityManager db;

  public <T> T lock(Class<T> type, long id) {
    T obj = db.find(type, id, PESSIMISTIC_WRITE);
    if (obj == null) throw new IllegalArgumentException("Không tìm thấy dữ liệu");
    return obj;
  }

  public void receive(
      long product,
      long partner,
      String code,
      LocalDate made,
      LocalDate expiry,
      int qty,
      long cost,
      String actor) {
    if (code.isBlank()
        || code.length() > 60
        || made.isAfter(LocalDate.now())
        || expiry.isBefore(made)
        || expiry.isBefore(LocalDate.now())
        || qty < 1
        || qty > 100000
        || cost < 0
        || cost > 1000000000) throw new IllegalArgumentException("Thông tin nhập kho không hợp lệ");
    var l = new Lot();
    l.cake = lock(SanPham.class, product);
    l.supplier = lock(Partner.class, partner);
    l.code = code.trim();
    l.made = made;
    l.expiry = expiry;
    l.cost = cost;
    db.persist(l);
    move(l, qty, "Nhập", actor, null);
  }

  public void discard(long id, int qty, String reason, String actor) {
    if (qty < 1 || !List.of("Hư hỏng", "Tiêu hủy", "Xuất khác").contains(reason))
      throw new IllegalArgumentException("Kiểm tra số lượng và lý do");
    var l = lock(Lot.class, id);
    if (reason.equals("Xuất khác") && l.available() < qty)
      throw new IllegalArgumentException("Lô không khả dụng");
    move(l, -qty, reason, actor, null);
  }

  private Voucher voucher(String reason, String actor, DonHang order) {
    var v = new Voucher();
    v.actor = actor;
    v.reason = reason;
    v.purchase = order;
    db.persist(v);
    return v;
  }

  private void move(Lot l, int delta, String reason, String actor, DonHang order) {
    move(l, delta, voucher(reason, actor, order));
  }

  private void move(Lot l, int delta, Voucher v) {
    if ((long) l.qty + delta < 0) throw new IllegalArgumentException("Không đủ tồn kho");
    l.qty += delta;
    var row = new Movement();
    row.lot = l;
    row.delta = delta;
    row.voucher = v;
    v.items.add(row);
    db.persist(row);
  }

  public DonHang checkout(long uid, Map<Long, Integer> cart, String address) {
    var user = lock(KhachHang.class, uid);
    var order = new DonHang();
    order.setKhachHang(user);
    order.setDiaChiGiaoHang(address);
    var total = BigDecimal.ZERO;
    var text = new StringJoiner("; ");
    for (var item : new TreeMap<>(cart).entrySet()) {
      var p = lock(SanPham.class, item.getKey());
      int left = item.getValue();
      if (!p.isConHang() || left < 1 || left > 99)
        throw new IllegalArgumentException("Bánh đã ngừng bán hoặc sai số lượng");
      var sub = p.getGia().multiply(BigDecimal.valueOf(left));
      total = total.add(sub);
      text.add(p.getTen() + " x " + left + " = " + sub + " VND");
      var lots =
          db.createQuery(
                  "from Lot where cake=:p and qty>0 and made<=:today and expiry>=:today order by"
                      + " expiry,id",
                  Lot.class)
              .setParameter("p", p)
              .setParameter("today", LocalDate.now())
              .setLockMode(PESSIMISTIC_WRITE)
              .getResultList();
      for (var l : lots) {
        int take = Math.min(left, l.available());
        if (take == 0) continue;
        var line = new SaleLine();
        line.lot = l;
        line.qty = take;
        line.title = p.getTen();
        line.price = p.getGia();
        line.purchase = order;
        order.lines.add(line);
        left -= take;
        if (left == 0) break;
      }
      if (left != 0) throw new IllegalArgumentException("Không đủ bánh còn hạn: " + p.getTen());
    }
    if (total.signum() <= 0 || total.precision() > 12 || text.length() > 2500)
      throw new IllegalArgumentException("Kiểm tra lại giá trị và kích thước đơn");
    order.setChiTiet(text.toString());
    order.setTongTien(total);
    db.persist(order);
    var sale = voucher("Bán", user.getEmail(), order);
    for (var line : order.lines) move(line.lot, -line.qty, sale);
    var receipt = new Receipt();
    receipt.purchase = order;
    db.persist(receipt);
    return order;
  }

  public void cancelOwn(long id, long customer, String actor) {
    var order = lock(DonHang.class, id);
    if (!order.getKhachHang().getId().equals(customer))
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.FORBIDDEN);
    if (!order.getTrangThai().equals("Đã tiếp nhận"))
      throw new IllegalArgumentException("Đơn đã được xử lý. Vui lòng liên hệ cửa hàng.");
    status(id, "Đã hủy", actor);
  }

  public void status(long id, String next, String actor) {
    var d = lock(DonHang.class, id);
    if (!d.transitions().contains(next))
      throw new IllegalArgumentException("Không thể chuyển trạng thái");
    if (next.equals("Đã hủy")) {
      Voucher returned = null, waste = null;
      for (var line : d.lines) {
        var l = lock(Lot.class, line.lot.id);
        db.refresh(l, PESSIMISTIC_WRITE);
        if (returned == null) returned = voucher("Hoàn", actor, d);
        move(l, line.qty, returned);
        if (d.getTrangThai().equals("Đang giao") || l.expiry.isBefore(LocalDate.now())) {
          if (waste == null) waste = voucher("Tiêu hủy", actor, d);
          move(l, -line.qty, waste);
        }
      }
    } else {
      if (d.lines.stream().anyMatch(i -> i.lot.expiry.isBefore(LocalDate.now())))
        throw new IllegalArgumentException("Đơn chứa lô hết hạn");
      if (next.equals("Hoàn thành")) d.completed = LocalDateTime.now();
    }
    d.setTrangThai(next);
  }
}
