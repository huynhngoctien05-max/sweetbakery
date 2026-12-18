package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.KhachHang;
import com.example.sweetbakery.model.SanPham;
import com.example.sweetbakery.repository.KhachHangRepository;
import com.example.sweetbakery.repository.SanPhamRepository;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@lombok.RequiredArgsConstructor
public class GioHangController {
  private final SanPhamRepository sanPhamRepository;
  private final KhachHangRepository khachHangRepository;
  private final com.example.sweetbakery.service.Carts carts;
  private final com.example.sweetbakery.service.Mailer mail;

  private final com.example.sweetbakery.service.Stock stock;

  @PostMapping("/tai-khoan/don-hang/{id}/huy")
  public String cancel(
      @PathVariable long id,
      @SessionAttribute Long khachHangId,
      java.security.Principal actor,
      org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
    stock.cancelOwn(id, khachHangId, actor.getName());
    flash.addFlashAttribute("notice", "Đã hủy đơn #" + id);
    return "redirect:/tai-khoan/don-hang";
  }

  @PostMapping("/gio-hang/them/{id}")
  public String them(
      @PathVariable Long id, @RequestParam(defaultValue = "1") int soLuong, HttpSession session) {
    if (sanPhamRepository.findById(id).filter(SanPham::isConHang).isPresent())
      carts.edit(
          session,
          c -> c.put(id, Math.min(99, c.getOrDefault(id, 0) + Math.max(1, Math.min(soLuong, 20)))));
    return "redirect:/gio-hang";
  }

  @GetMapping("/gio-hang")
  public String xemGioHang(HttpSession session, Model model) {
    populateCart(session, model);
    return "gio-hang";
  }

  @PostMapping("/gio-hang/cap-nhat")
  public String capNhat(@RequestParam Map<String, String> params, HttpSession session) {
    carts.edit(
        session,
        c -> {
          for (Long id : new ArrayList<>(c.keySet())) {
            try {
              int q = Integer.parseInt(params.getOrDefault("soLuong_" + id, c.get(id).toString()));
              if (q <= 0) c.remove(id);
              else c.put(id, Math.min(q, 99));
            } catch (NumberFormatException ignored) {
            }
          }
        });
    return "redirect:/gio-hang";
  }

  @PostMapping("/gio-hang/xoa/{id}")
  public String xoa(@PathVariable Long id, HttpSession session) {
    carts.edit(session, c -> c.remove(id));
    return "redirect:/gio-hang";
  }

  private void populateCart(HttpSession session, Model model) {
    Map<Long, Integer> c = carts.read(session);
    List<Map<String, Object>> items = new ArrayList<>();
    BigDecimal total = BigDecimal.ZERO;
    for (var e : c.entrySet()) {
      Optional<SanPham> op = sanPhamRepository.findById(e.getKey());
      if (op.isEmpty()) continue;
      SanPham p = op.get();
      int q = e.getValue();
      BigDecimal subtotal = p.getGia().multiply(BigDecimal.valueOf(q));
      total = total.add(subtotal);
      Map<String, Object> row = new HashMap<>();
      row.put("sanPham", p);
      row.put("soLuong", q);
      row.put("thanhTien", subtotal);
      items.add(row);
    }
    model.addAttribute("items", items);
    model.addAttribute("tongTien", total);
  }

  @GetMapping("/thanh-toan")
  public String trangThanhToan(HttpSession session, Model model) {
    if (!(session.getAttribute("khachHangId") instanceof Long)) return "redirect:/dang-nhap";
    populateCart(session, model);
    if (carts.read(session).isEmpty()) return "redirect:/gio-hang";
    return "thanh-toan";
  }

  @PostMapping("/thanh-toan")
  public String datHang(@RequestParam String diaChi, HttpSession session, Model model) {
    Object userId = session.getAttribute("khachHangId");
    if (!(userId instanceof Long)) return "redirect:/dang-nhap";
    Map<Long, Integer> c = carts.read(session);
    if (c.isEmpty()) return "redirect:/gio-hang";
    if (diaChi == null || diaChi.trim().length() < 8 || diaChi.trim().length() > 250) {
      populateCart(session, model);
      model.addAttribute("loi", "Vui lòng nhập địa chỉ giao hàng từ 8 đến 250 ký tự.");
      return "thanh-toan";
    }
    KhachHang user = khachHangRepository.findById((Long) userId).orElse(null);
    if (user == null) return "redirect:/dang-nhap";
    try {
      var saved = carts.submit(user.getId(), diaChi.trim());
      session.setAttribute("donHangVuaDat", saved.getId());
      session.setAttribute(
          "mailStatus",
          mail.send(user.getEmail(), "Đơn #" + saved.getId() + " " + saved.getChiTiet()));
      return "redirect:/don-hang-thanh-cong";
    } catch (IllegalArgumentException ex) {
      populateCart(session, model);
      model.addAttribute("loi", ex.getMessage());
      return "thanh-toan";
    }
  }

  @GetMapping("/don-hang-thanh-cong")
  public String thanhCong(HttpSession session, Model model) {
    if (session.getAttribute("donHangVuaDat") == null) return "redirect:/tai-khoan/don-hang";
    model.addAttribute("maDonHang", session.getAttribute("donHangVuaDat"));
    return "don-hang-thanh-cong";
  }
}
