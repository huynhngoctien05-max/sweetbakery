package com.example.sweetbakery.exception;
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
@ControllerAdvice public class Problems {
@ExceptionHandler({IllegalArgumentException.class,org.springframework.dao.DataIntegrityViolationException.class,org.springframework.web.multipart.MaxUploadSizeExceededException.class})
@ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
String invalid(Exception e,Model m){m.addAttribute("reason",e instanceof IllegalArgumentException?e.getMessage():"Dữ liệu trùng, đang được sử dụng hoặc vượt giới hạn.");return "error/400";}
}
