package com.example.sweetbakery.model;

import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Entity
public class Category {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(unique = true, length = 80)
  public String name;
}
