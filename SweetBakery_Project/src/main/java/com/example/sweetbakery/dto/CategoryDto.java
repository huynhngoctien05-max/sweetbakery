package com.example.sweetbakery.dto;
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
import jakarta.validation.constraints.*;
public record CategoryDto(Long id,@NotBlank @Size(max=80) String name){public static CategoryDto of(Category c){return new CategoryDto(c.id,c.name);}}
