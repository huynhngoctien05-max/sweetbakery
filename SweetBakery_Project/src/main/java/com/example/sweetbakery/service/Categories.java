package com.example.sweetbakery.service;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import jakarta.persistence.EntityManager;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Service
@Transactional
@RequiredArgsConstructor
public class Categories {
  final EntityManager db;
  final Stock stock;

  public List<Category> all() {
    return db.createQuery("from Category order by name", Category.class).getResultList();
  }

  @org.springframework.context.event.EventListener(
      org.springframework.boot.context.event.ApplicationReadyEvent.class)
  public void init() {
    for (String name :
        db.createQuery("select distinct danhMuc from SanPham", String.class).getResultList())
      if (db.createQuery("from Category where name=:n")
          .setParameter("n", name)
          .getResultList()
          .isEmpty()) save(null, name);
  }

  public Category save(Long id, String name) {
    if (name.isBlank() || name.length() > 80)
      throw new IllegalArgumentException("Kiểm tra tên danh mục");
    Category c = id == null ? new Category() : stock.lock(Category.class, id);
    if (id != null)
      db.createQuery("update SanPham set danhMuc=:n where danhMuc=:old")
          .setParameter("n", name.trim())
          .setParameter("old", c.name)
          .executeUpdate();
    c.name = name.trim();
    db.persist(c);
    return c;
  }

  public void delete(long id) {
    var c = stock.lock(Category.class, id);
    if (db.createQuery("select count(p) from SanPham p where danhMuc=:n", Long.class)
            .setParameter("n", c.name)
            .getSingleResult()
        > 0) throw new IllegalArgumentException("Danh mục đang có bánh");
    db.remove(c);
  }
}
