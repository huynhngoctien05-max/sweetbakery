package com.example.sweetbakery.repository;

import com.example.sweetbakery.model.SanPham;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SanPhamRepository extends JpaRepository<SanPham, Long> {
    List<SanPham> findByConHangTrueOrderByNoiBatDescIdAsc();

    @Query("""
        select p from SanPham p
        where p.conHang = true
          and (:tuKhoa = '' or locate(lower(:tuKhoa), lower(p.ten)) > 0
               or locate(lower(:tuKhoa), lower(p.danhMuc)) > 0)
          and (:danhMuc = '' or p.danhMuc = :danhMuc)
          and p.gia >= :giaTu and p.gia <= :giaDen
        """)
    Page<SanPham> timKiem(@Param("tuKhoa") String tuKhoa,
                          @Param("danhMuc") String danhMuc,
                          @Param("giaTu") BigDecimal giaTu,
                          @Param("giaDen") BigDecimal giaDen,
                          Pageable pageable);

    @Query("select distinct p.danhMuc from SanPham p where p.conHang = true order by p.danhMuc")
    List<String> danhMucDangBan();

    List<SanPham> findTop4ByDanhMucAndConHangTrueAndIdNotOrderByIdDesc(String danhMuc, Long id);
}
