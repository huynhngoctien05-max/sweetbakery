package com.example.sweetbakery.scheduler;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@org.springframework.scheduling.annotation.EnableScheduling
@org.springframework.stereotype.Component
@RequiredArgsConstructor
public class Warnings {
  final jakarta.persistence.EntityManager db;

  @org.springframework.beans.factory.annotation.Value("${stock.days:3}")
  int days;

  @org.springframework.beans.factory.annotation.Value("${stock.low:5}")
  int low;

  public String warning(Lot l) {
    return l.qty == 0
        ? "Hết hàng"
        : l.available() == 0
            ? "Hết hạn"
            : !l.expiry.isAfter(LocalDate.now().plusDays(days))
                ? "Sắp hết hạn"
                : l.qty <= low ? "Còn ít" : "Còn hạn";
  }

  @org.springframework.scheduling.annotation.Scheduled(cron = "0 0 7 * * *")
  public void check() {
    for (var l : db.createQuery("from Lot", Lot.class).getResultList())
      if (!warning(l).equals("Còn hạn"))
        org.slf4j.LoggerFactory.getLogger(getClass()).warn("Lô {}: {}", l.id, warning(l));
  }
}
