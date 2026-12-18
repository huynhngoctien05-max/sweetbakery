package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.KhachHang;
import com.example.sweetbakery.repository.DonHangRepository;
import com.example.sweetbakery.repository.KhachHangRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class TaiKhoanController {
  private final KhachHangRepository khachHangRepository;
  private final DonHangRepository donHangRepository;
  private final PasswordEncoder passwordEncoder;

  public TaiKhoanController(KhachHangRepository k, DonHangRepository d, PasswordEncoder p) {
    this.khachHangRepository = k;
    this.donHangRepository = d;
    this.passwordEncoder = p;
  }

  @GetMapping("/dang-ky")
  public String trangDangKy() {
    return "dang-ky";
  }

  @PostMapping("/dang-ky")
  public String dangKy(
      @RequestParam String hoTen,
      @RequestParam String email,
      @RequestParam String soDienThoai,
      @RequestParam String matKhau,
      @RequestParam String xacNhanMatKhau,
      Model model) {
    hoTen = hoTen.trim();
    email = email.trim().toLowerCase();
    soDienThoai = soDienThoai.trim();
    if (hoTen.length() > 100
        || email.length() > 160
        || matKhau.getBytes().length > 72
        || hoTen.length() < 2
        || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        || !soDienThoai.matches("[0-9+() .-]{9,20}")
        || matKhau.length() < 8) {
      model.addAttribute(
          "loi", "Vui lòng nhập họ tên, email, số điện thoại hợp lệ và mật khẩu ít nhất 8 ký tự.");
      return "dang-ky";
    }
    if (!matKhau.equals(xacNhanMatKhau)) {
      model.addAttribute("loi", "Mật khẩu xác nhận chưa khớp.");
      return "dang-ky";
    }
    if (khachHangRepository.existsByEmailIgnoreCase(email)) {
      model.addAttribute("loi", "Email này đã được đăng ký.");
      return "dang-ky";
    }
    KhachHang k = new KhachHang();
    k.setHoTen(hoTen);
    k.setEmail(email);
    k.setSoDienThoai(soDienThoai);
    k.setMatKhau(passwordEncoder.encode(matKhau));
    khachHangRepository.save(k);
    model.addAttribute("thanhCong", "Đăng ký thành công. Bạn có thể đăng nhập ngay.");
    return "dang-nhap";
  }

  @GetMapping("/dang-nhap")
  public String trangDangNhap() {
    return "dang-nhap";
  }

  @GetMapping("/quen-mat-khau")
  public String trangQuenMatKhau() {
    return "quen-mat-khau";
  }

  @GetMapping("/tai-khoan/don-hang")
  public String lichSuDonHang(HttpSession session, Model model) {
    Object id = session.getAttribute("khachHangId");
    if (!(id instanceof Long)) return "redirect:/dang-nhap";
    model.addAttribute(
        "donHangs", donHangRepository.findByKhachHang_IdOrderByNgayDatDesc((Long) id));
    return "don-hang";
  }
}
