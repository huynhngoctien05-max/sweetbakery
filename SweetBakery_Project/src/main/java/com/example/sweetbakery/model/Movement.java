package com.example.sweetbakery.model;

import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Entity
public class Movement {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @ManyToOne public Lot lot;
  @ManyToOne public Voucher voucher;
  public int delta;
}
