package com.example.sweetbakery.model;
import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.*; @Entity @Table(indexes=@Index(name="idx_fefo",columnList="cake_id,expiry,id")) public class Lot{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id; @ManyToOne(optional=false) public SanPham cake; @Column(unique=true) public String code; public LocalDate made,expiry; public int qty;public long cost; @ManyToOne public Partner supplier;
public int available(){return expiry.isBefore(LocalDate.now())||made.isAfter(LocalDate.now())?0:qty;}}
