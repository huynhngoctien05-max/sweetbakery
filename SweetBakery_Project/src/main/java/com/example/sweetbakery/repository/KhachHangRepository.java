package com.example.sweetbakery.repository;

import com.example.sweetbakery.model.KhachHang;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KhachHangRepository extends JpaRepository<KhachHang, Long> {
  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  Optional<KhachHang> findLockedByEmailIgnoreCase(String email);

  Optional<KhachHang> findByEmailIgnoreCase(String email);

  boolean existsByEmailIgnoreCase(String email);
}
