package com.example.sweetbakery.service;

import com.example.sweetbakery.model.SanPham;
import com.example.sweetbakery.repository.SanPhamRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SanPhamService {
    private static final BigDecimal MAX_GIA = new BigDecimal("999999999999");
    private final SanPhamRepository repository;

    public SanPhamService(SanPhamRepository repository) {
        this.repository = repository;
    }

    public Page<SanPham> timKiem(String tuKhoa, String danhMuc, BigDecimal giaTu,
                                BigDecimal giaDen, String sapXep, int trang) {
        BigDecimal min = giaTu == null ? BigDecimal.ZERO : giaTu;
        BigDecimal max = giaDen == null ? MAX_GIA : giaDen;
        if (min.signum() < 0 || max.compareTo(min) < 0) {
            throw new IllegalArgumentException("Khoảng giá không hợp lệ.");
        }
        Sort sort = switch (sapXep == null ? "" : sapXep) {
            case "gia-tang" -> Sort.by("gia").ascending().and(Sort.by("id").ascending());
            case "gia-giam" -> Sort.by("gia").descending().and(Sort.by("id").ascending());
            case "moi-nhat" -> Sort.by("id").descending();
            default -> Sort.by("noiBat").descending().and(Sort.by("id").ascending());
        };
        return repository.timKiem(tuKhoa == null ? "" : tuKhoa.trim(),
            danhMuc == null ? "" : danhMuc.trim(), min, max,
            PageRequest.of(Math.max(0, trang), 8, sort));
    }

    public List<String> danhMucDangBan() {
        return repository.danhMucDangBan();
    }

    public List<SanPham> lienQuan(SanPham sanPham) {
        return repository.findTop4ByDanhMucAndConHangTrueAndIdNotOrderByIdDesc(
            sanPham.getDanhMuc(), sanPham.getId());
    }
}
