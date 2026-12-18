package com.example.sweetbakery.dto;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

public record CategoryDto(Long id, @NotBlank @Size(max = 80) String name) {
  public static CategoryDto of(Category c) {
    return new CategoryDto(c.id, c.name);
  }
}
