package com.example.sweetbakery.model;

import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Entity
public class SaleLine {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @ManyToOne public DonHang purchase;
  @ManyToOne public Lot lot;
  public int qty;
  public BigDecimal price;
  public String title;
}
