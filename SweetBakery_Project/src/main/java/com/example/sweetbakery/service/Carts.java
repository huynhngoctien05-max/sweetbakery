package com.example.sweetbakery.service;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import jakarta.servlet.http.HttpSession;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class Carts {
  final Stock stock;

  @SuppressWarnings("unchecked")
  private Map<Long, Integer> current(HttpSession s) {
    if (s.getAttribute("khachHangId") instanceof Long uid)
      return stock.lock(KhachHang.class, uid).basket;
    if (s.getAttribute("guest") == null)
      s.setAttribute("guest", new java.util.concurrent.ConcurrentHashMap<Long, Integer>());
    return (Map<Long, Integer>) s.getAttribute("guest");
  }

  @Transactional
  public void merge(HttpSession s, long uid) {
    if (s.getAttribute("guest") instanceof Map<?, ?> guest) {
      var target = stock.lock(KhachHang.class, uid).basket;
      guest.forEach((id, q) -> target.merge((Long) id, (Integer) q, (a, b) -> Math.min(99, a + b)));
      s.removeAttribute("guest");
    }
  }

  @Transactional
  public void edit(HttpSession s, java.util.function.Consumer<Map<Long, Integer>> edit) {
    edit.accept(current(s));
  }

  @Transactional
  public Map<Long, Integer> read(HttpSession s) {
    return new TreeMap<>(current(s));
  }

  @Transactional
  public DonHang submit(long uid, String address) {
    var basket = stock.lock(KhachHang.class, uid).basket;
    if (basket.isEmpty()) throw new IllegalArgumentException("Giỏ hàng trống");
    var d = stock.checkout(uid, basket, address);
    basket.clear();
    return d;
  }
}
