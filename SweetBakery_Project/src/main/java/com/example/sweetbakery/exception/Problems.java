package com.example.sweetbakery.exception;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.time.*;
import java.util.*;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@ControllerAdvice
public class Problems {
  @ExceptionHandler({
    IllegalArgumentException.class,
    org.springframework.dao.DataIntegrityViolationException.class,
    org.springframework.web.multipart.MaxUploadSizeExceededException.class
  })
  @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
  String invalid(Exception e, Model m) {
    m.addAttribute(
        "reason",
        e instanceof IllegalArgumentException
            ? e.getMessage()
            : "Dữ liệu trùng, đang được sử dụng hoặc vượt giới hạn.");
    return "error/400";
  }
}
