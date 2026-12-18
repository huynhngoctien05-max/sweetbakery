package com.example.sweetbakery.model;

import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Entity
public class Feedback {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @ManyToOne public KhachHang author;
  @ManyToOne public SanPham cake;

  @Column(length = 1000)
  public String message;

  public boolean approved;
}
