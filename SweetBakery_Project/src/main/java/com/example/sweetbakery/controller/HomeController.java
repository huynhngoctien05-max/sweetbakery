package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.SanPham;
import com.example.sweetbakery.repository.SanPhamRepository;
import com.example.sweetbakery.service.SanPhamService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class HomeController {
  private final jakarta.persistence.EntityManager db;
  private final SanPhamRepository sanPhamRepository;
  private final SanPhamService sanPhamService;

  public HomeController(
      SanPhamRepository sanPhamRepository,
      SanPhamService sanPhamService,
      jakarta.persistence.EntityManager db) {
    this.db = db;
    this.sanPhamRepository = sanPhamRepository;
    this.sanPhamService = sanPhamService;
  }

  @GetMapping("/")
  public String home(@RequestParam(required = false) String tuKhoa, Model model) {
    var products = sanPhamRepository.findByConHangTrueOrderByNoiBatDescIdAsc();
    if (tuKhoa != null && !tuKhoa.isBlank()) {
      String q = tuKhoa.trim().toLowerCase();
      products =
          products.stream()
              .filter(
                  p ->
                      p.getTen().toLowerCase().contains(q)
                          || p.getDanhMuc().toLowerCase().contains(q))
              .toList();
    }
    model.addAttribute("groups", sanPhamService.danhMucDangBan());
    model.addAttribute("sanPhams", products);
    model.addAttribute("tuKhoa", tuKhoa == null ? "" : tuKhoa);
    return "home";
  }

  @GetMapping("/san-pham/{id}")
  public String chiTiet(@PathVariable Long id, Model model) {
    SanPham p = sanPhamRepository.findById(id).orElse(null);
    if (p == null || !p.isConHang())
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.NOT_FOUND);
    model.addAttribute("sanPham", p);
    model.addAttribute(
        "reviews",
        db.createQuery(
                "from Feedback where approved=true and cake=:p",
                com.example.sweetbakery.model.Feedback.class)
            .setParameter("p", p)
            .getResultList());
    model.addAttribute("lienQuan", sanPhamService.lienQuan(p));
    return "product-detail";
  }
}
