package com.example.sweetbakery.model;

import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Entity
public class Voucher {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public String actor, reason;
  public LocalDateTime stamp = LocalDateTime.now();
  @ManyToOne public DonHang purchase;

  @OneToMany(mappedBy = "voucher", cascade = CascadeType.PERSIST)
  public List<Movement> items = new ArrayList<>();
}
