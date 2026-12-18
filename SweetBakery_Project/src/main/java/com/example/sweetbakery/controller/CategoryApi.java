package com.example.sweetbakery.controller;

import com.example.sweetbakery.dto.CategoryDto;
import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.validation.Valid;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryApi {
  @ExceptionHandler({IllegalArgumentException.class,org.springframework.dao.DataIntegrityViolationException.class})
  ResponseEntity<Map<String,String>> conflict(){return ResponseEntity.status(409).body(Map.of("error","Kiểm tra tên trùng hoặc danh mục đang sử dụng."));}

  final Categories categories;
  final jakarta.persistence.EntityManager db;

  @GetMapping
  ResponseEntity<List<CategoryDto>> list() {
    return ResponseEntity.ok(categories.all().stream().map(CategoryDto::of).toList());
  }

  @GetMapping("/{id}")
  ResponseEntity<CategoryDto> one(@PathVariable long id) {
    return ResponseEntity.of(Optional.ofNullable(db.find(Category.class, id)).map(CategoryDto::of));
  }

  @PostMapping
  ResponseEntity<CategoryDto> create(@Valid @RequestBody CategoryDto data) {
    return ResponseEntity.status(201).body(CategoryDto.of(categories.save(null, data.name())));
  }

  @PutMapping("/{id}")
  ResponseEntity<CategoryDto> update(@PathVariable long id, @Valid @RequestBody CategoryDto data) {
    return ResponseEntity.ok(CategoryDto.of(categories.save(id, data.name())));
  }

  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@PathVariable long id) {
    categories.delete(id);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/csrf")
  Map<String, String> token(org.springframework.security.web.csrf.CsrfToken csrf) {
    return Map.of("token", csrf.getToken());
  }
}
