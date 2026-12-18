package com.example.sweetbakery;

import com.example.sweetbakery.model.SanPham;
import com.example.sweetbakery.repository.SanPhamRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SanPhamRepositoryTest extends IsolatedDatabase {
    @Autowired SanPhamRepository repository;

    @Test
    void locTheoDanhMucGiaVaTuKhoaChiHienHangDangBan() {
        add("Bánh test A", "Danh mục test", 100, true);
        add("Bánh test B", "Danh mục test", 200, true);
        add("Bánh test C", "Danh mục test", 150, false);
        add("Bánh test D", "Danh mục khác", 150, true);
        var result = repository.timKiem("BÁNH TEST", "Danh mục test",
            BigDecimal.valueOf(100), BigDecimal.valueOf(200),
            PageRequest.of(0, 1, Sort.by("gia").ascending()));
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).extracting(SanPham::getTen).containsExactly("Bánh test A");
        assertThat(result.hasNext()).isTrue();
    }

    private void add(String ten, String danhMuc, long gia, boolean conHang) {
        var p = new SanPham();
        p.setTen(ten); p.setDanhMuc(danhMuc); p.setMoTa("Dữ liệu kiểm thử");
        p.setGia(BigDecimal.valueOf(gia)); p.setConHang(conHang);
        repository.save(p);
    }
}
