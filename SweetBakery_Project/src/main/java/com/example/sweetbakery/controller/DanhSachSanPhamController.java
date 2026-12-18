package com.example.sweetbakery.controller;

import com.example.sweetbakery.service.SanPhamService;
import java.math.BigDecimal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DanhSachSanPhamController {
    private final SanPhamService service;

    public DanhSachSanPhamController(SanPhamService service) {
        this.service = service;
    }

    @GetMapping("/san-pham")
    public String danhSach(@RequestParam(defaultValue = "") String tuKhoa,
                           @RequestParam(defaultValue = "") String danhMuc,
                           @RequestParam(required = false) BigDecimal giaTu,
                           @RequestParam(required = false) BigDecimal giaDen,
                           @RequestParam(defaultValue = "noi-bat") String sapXep,
                           @RequestParam(defaultValue = "0") int trang, Model model) {
        model.addAttribute("tuKhoa", tuKhoa);
        model.addAttribute("danhMuc", danhMuc);
        model.addAttribute("giaTu", giaTu);
        model.addAttribute("giaDen", giaDen);
        model.addAttribute("sapXep", sapXep);
        model.addAttribute("danhMucs", service.danhMucDangBan());
        try {
            model.addAttribute("ketQua", service.timKiem(tuKhoa, danhMuc, giaTu, giaDen, sapXep, trang));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("loi", ex.getMessage());
            model.addAttribute("ketQua", org.springframework.data.domain.Page.empty());
        }
        return "danh-sach-san-pham";
    }
}
