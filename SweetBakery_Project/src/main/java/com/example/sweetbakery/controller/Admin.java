package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@org.springframework.stereotype.Controller
@RequiredArgsConstructor
public class Admin {
  final EntityManager db;
  final Categories categories;
  final Stock stock;
  final com.example.sweetbakery.scheduler.Warnings warnings;

  String done(RedirectAttributes flash) {
    flash.addFlashAttribute("notice", "Đã cập nhật");
    return "redirect:/admin";
  }

  @GetMapping("/admin")
  @Transactional(readOnly = true)
  String admin(
      Model m,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String category,
      @RequestParam(defaultValue = "0") int page) {
    m.addAttribute("q", q);
    m.addAttribute("category", category);
    m.addAttribute("page", Math.max(page, 0));
    var results =
        db.createQuery(
                "from SanPham where lower(ten) like lower(:q) and (:c='' or danhMuc=:c) order by id"
                    + " desc",
                SanPham.class)
            .setParameter("q", "%" + q + "%")
            .setParameter("c", category)
            .setFirstResult(Math.max(0, page) * 8)
            .setMaxResults(9)
            .getResultList();
    m.addAttribute("cakes", results.stream().limit(8).toList());
    m.addAttribute("hasNext", results.size() > 8);
    m.addAttribute("warnings", warnings);
    m.addAttribute(
        "balances",
        db.createNativeQuery(
                """
select p.danh_muc,p.ten,coalesce(sum(l.qty),0),
  sum(case when p.con_hang=true and l.made<=:today and l.expiry>=:today then l.qty else 0 end)
from san_pham p left join lot l on p.id=l.cake_id
group by p.danh_muc,p.ten,p.id order by p.danh_muc,p.ten
""")
            .setParameter("today", LocalDate.now())
            .getResultList());
    m.addAttribute("categories", categories.all());
    for (String type : List.of("SanPham", "Partner", "Lot", "KhachHang", "Feedback", "Movement"))
      m.addAttribute(type, db.createQuery("from " + type + " order by id desc").getResultList());
    m.addAttribute(
        "orders",
        db.createQuery("select d from DonHang d join fetch d.khachHang order by d.id desc")
            .getResultList());
    return "admin";
  }

  @PostMapping("/admin/category")
  String category(
      @RequestParam(required = false) Long id,
      @RequestParam String name,
      @RequestParam(defaultValue = "false") boolean remove,
      RedirectAttributes f) {
    if (remove) categories.delete(id);
    else categories.save(id, name);
    return done(f);
  }

  @PostMapping("/admin/partner")
  @Transactional
  String partner(
      @RequestParam(required = false) Long id,
      @RequestParam String name,
      @RequestParam(defaultValue = "false") boolean remove,
      RedirectAttributes f) {
    if (name.isBlank() || name.length() > 120)
      throw new IllegalArgumentException("Tên không hợp lệ");
    var p = id == null ? new Partner() : stock.lock(Partner.class, id);
    if (remove) {
      if (!db.createQuery("from Lot where supplier=:p")
          .setParameter("p", p)
          .setMaxResults(1)
          .getResultList()
          .isEmpty()) throw new IllegalArgumentException("Nhà cung cấp đang được sử dụng");
      db.remove(p);
    } else {
      p.name = name.trim();
      db.persist(p);
    }
    return done(f);
  }

  @PostMapping("/admin/account")
  @Transactional
  String account(
      @RequestParam long id,
      @RequestParam String action,
      Principal principal,
      RedirectAttributes f) {
    var u = stock.lock(KhachHang.class, id);
    if (u.getEmail().equalsIgnoreCase(principal.getName()))
      throw new IllegalArgumentException("Không thể tự đổi quyền");
    if (!Set.of("role", "lock").contains(action))
      throw new IllegalArgumentException("Thao tác không hợp lệ");
    if (action.equals("role")) u.manager = !u.admin();
    else u.locked = !Boolean.TRUE.equals(u.locked);
    u.revision = UUID.randomUUID().toString();
    return done(f);
  }

  @PostMapping("/admin/receive")
  String receive(
      @RequestParam long product,
      @RequestParam long partner,
      @RequestParam String code,
      @RequestParam LocalDate made,
      @RequestParam LocalDate expiry,
      @RequestParam int qty,
      @RequestParam long cost,
      Principal p,
      RedirectAttributes f) {
    stock.receive(product, partner, code, made, expiry, qty, cost, p.getName());
    return done(f);
  }

  @PostMapping("/admin/discard")
  String discard(
      @RequestParam long id,
      @RequestParam int qty,
      @RequestParam String reason,
      Principal p,
      RedirectAttributes f) {
    stock.discard(id, qty, reason, p.getName());
    return done(f);
  }

  @PostMapping("/admin/order")
  String order(
      @RequestParam long id, @RequestParam String next, Principal p, RedirectAttributes f) {
    stock.status(id, next, p.getName());
    return done(f);
  }

  @PostMapping("/admin/product")
  @Transactional
  String product(
      @RequestParam(required = false) Long id,
      @RequestParam String title,
      @RequestParam long category,
      @RequestParam String description,
      @RequestParam long price,
      @RequestParam(defaultValue = "false") boolean featured,
      @RequestParam(defaultValue = "false") boolean active,
      @RequestParam(required = false) MultipartFile image,
      RedirectAttributes f)
      throws java.io.IOException {
    if (title.isBlank()
        || title.length() > 120
        || description.isBlank()
        || description.length() > 1500
        || price < 1
        || price > 999999999999L) throw new IllegalArgumentException("Kiểm tra tên, giá và mô tả");
    var c = stock.lock(Category.class, category);
    var p = id == null ? new SanPham() : stock.lock(SanPham.class, id);
    if (image != null && !image.isEmpty()) {
      try (var stream = javax.imageio.ImageIO.createImageInputStream(image.getInputStream())) {
        var readers = javax.imageio.ImageIO.getImageReaders(stream);
        if (!readers.hasNext() || image.getSize() > 2097152)
          throw new IllegalArgumentException("Ảnh không hợp lệ");
        var reader = readers.next();
        try {
          reader.setInput(stream);
          if (!Set.of("PNG", "JPEG").contains(reader.getFormatName().toUpperCase())
              || reader.getWidth(0) > 4000
              || reader.getHeight(0) > 4000)
            throw new IllegalArgumentException("Chỉ nhận PNG/JPEG tối đa 4000 px");
          var dir = java.nio.file.Files.createDirectories(java.nio.file.Path.of("data/uploads"));
          var file = dir.resolve(UUID.randomUUID() + ".png");
          javax.imageio.ImageIO.write(reader.read(0), "png", file.toFile());
          p.setAnh("/uploads/" + file.getFileName());
        } finally {
          reader.dispose();
        }
      } catch (javax.imageio.IIOException ex) {
        throw new IllegalArgumentException("Tệp ảnh bị hỏng");
      }
    }
    p.setTen(title);
    p.setGia(BigDecimal.valueOf(price));
    p.setDanhMuc(c.name);
    p.setMoTa(description);
    p.setConHang(active);
    p.setNoiBat(featured);
    db.persist(p);
    return done(f);
  }

  @PostMapping("/tai-khoan/feedback")
  @Transactional
  String feedback(
      @SessionAttribute Long khachHangId,
      @RequestParam(required = false) Long product,
      @RequestParam String message,
      RedirectAttributes f) {
    if (message.isBlank() || message.length() > 1000)
      throw new IllegalArgumentException("Nội dung cần 1–1000 ký tự");
    var row = new Feedback();
    row.author = db.find(KhachHang.class, khachHangId);
    if (product != null) row.cake = stock.lock(SanPham.class, product);
    row.message = message;
    db.persist(row);
    f.addFlashAttribute("notice", "Đã gửi phản hồi");
    return "redirect:/tai-khoan";
  }

  @PostMapping("/admin/feedback")
  @Transactional
  String moderate(@RequestParam long id, @RequestParam String action, RedirectAttributes f) {
    var row = stock.lock(Feedback.class, id);
    if (!Set.of("remove", "approve").contains(action))
      throw new IllegalArgumentException("Thao tác không hợp lệ");
    if (action.equals("remove")) db.remove(row);
    else row.approved = !row.approved;
    return done(f);
  }
}
