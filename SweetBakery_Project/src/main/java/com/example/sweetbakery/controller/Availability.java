package com.example.sweetbakery.controller;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@ControllerAdvice(assignableTypes = {HomeController.class, DanhSachSanPhamController.class})
@RequiredArgsConstructor
public class Availability {
  final jakarta.persistence.EntityManager db;

  @ModelAttribute("available")
  Map<Long, Long> available() {
    var totals = new HashMap<Long, Long>();
    for (var row :
        db.createQuery(
                "select l.cake.id,sum(l.qty) from Lot l where l.made<=:today and l.expiry>=:today"
                    + " and l.qty>0 group by l.cake.id",
                Object[].class)
            .setParameter("today", LocalDate.now())
            .getResultList()) totals.put((Long) row[0], (Long) row[1]);
    return totals;
  }
}
