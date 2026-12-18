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
import jakarta.persistence.*;
@Entity public class Voucher{
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
public String actor,reason;
public LocalDateTime stamp=LocalDateTime.now();
@ManyToOne public DonHang purchase;
@OneToMany(mappedBy="voucher",cascade=CascadeType.PERSIST) public List<Movement> items=new ArrayList<>();
}
