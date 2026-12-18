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
import jakarta.persistence.*; @Entity public class Category{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id; @Column(unique=true,length=80) public String name;}
