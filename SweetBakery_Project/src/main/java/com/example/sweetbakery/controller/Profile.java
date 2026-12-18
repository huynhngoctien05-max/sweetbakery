package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Controller
@RequiredArgsConstructor
public class Profile {
  final KhachHangRepository users;
  final PasswordEncoder encoder;
  final Mailer mail;

  @GetMapping("/tai-khoan")
  String view(@SessionAttribute Long khachHangId, Model m) {
    m.addAttribute("u", users.findById(khachHangId).orElseThrow());
    return "profile";
  }

  public record Form(
      @NotBlank @Size(max = 100) String name,
      @Pattern(regexp = "[0-9+ .()-]{9,20}") @NotNull String phone,
      @Past LocalDate birthday,
      String current,
      String password) {}

  @PostMapping("/tai-khoan")
  @Transactional
  String update(
      @SessionAttribute Long khachHangId,
      @jakarta.validation.Valid Form f,
      org.springframework.validation.BindingResult errors,
      Model m) {
    var u = users.findById(khachHangId).orElseThrow();
    if (errors.hasErrors()) {
      m.addAttribute("notice", "Thông tin chưa hợp lệ");
      return view(khachHangId, m);
    }
    if (f.password() != null && !f.password().isBlank()) {
      if (!encoder.matches(f.current(), u.getMatKhau()))
        throw new IllegalArgumentException("Sai mật khẩu");
      change(u, f.password());
    }
    u.setHoTen(f.name());
    u.setSoDienThoai(f.phone());
    u.birthday = f.birthday();
    m.addAttribute("notice", "Đã lưu");
    return view(khachHangId, m);
  }

  void change(KhachHang u, String pass) {
    if (pass.length() < 8 || pass.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new IllegalArgumentException("Mật khẩu cần từ 8 ký tự đến 72 byte");
    u.setMatKhau(encoder.encode(pass));
    u.resetHash = null;
    u.revision = UUID.randomUUID().toString();
  }

  @PostMapping("/quen-mat-khau")
  @Transactional
  String forgot(@RequestParam String email, Model m) {
    var user = users.findLockedByEmailIgnoreCase(email);
    String notice = "Nếu tài khoản tồn tại, hãy kiểm tra email.";
    if (mail.senderAvailable() && user.isPresent()) {
      var u = user.get();
      String token = UUID.randomUUID().toString();
      u.resetHash = encoder.encode(token);
      u.deadline = LocalDateTime.now().plusMinutes(15);
      users.save(u);
      String result = mail.send(u.getEmail(), "Mã đặt lại mật khẩu có hiệu lực 15 phút: " + token);
      if (!result.startsWith("Đã")) notice = result;
    }
    if (!mail.senderAvailable()) notice = "Chưa cấu hình SMTP.";
    m.addAttribute("loi", notice);
    return "quen-mat-khau";
  }

  @PostMapping("/reset")
  @Transactional
  String reset(
      @RequestParam String email, @RequestParam String token, @RequestParam String password) {
    var u = users.findLockedByEmailIgnoreCase(email).orElseThrow(IllegalArgumentException::new);
    if (u.resetHash == null
        || !u.deadline.isAfter(LocalDateTime.now())
        || !encoder.matches(token, u.resetHash))
      throw new IllegalArgumentException("Mã không hợp lệ");
    change(u, password);
    return "redirect:/dang-nhap";
  }
}
