package com.example.sweetbakery.report;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Controller
@RequiredArgsConstructor
public class Invoice {
  final DonHangRepository orders;

  @GetMapping(value = "/tai-khoan/pdf/{id}", produces = "application/pdf")
  @Transactional(readOnly = true)
  ResponseEntity<byte[]> invoice(
      @PathVariable long id,
      @SessionAttribute Long khachHangId,
      jakarta.servlet.http.HttpServletRequest req)
      throws java.io.IOException {
    var d =
        orders
            .findById(id)
            .orElseThrow(
                () ->
                    new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND));
    if (!req.isUserInRole("ADMIN") && !d.getKhachHang().getId().equals(khachHangId))
      return ResponseEntity.status(403).build();
    try (var doc = new PDDocument();
        var out = new java.io.ByteArrayOutputStream();
        var stream = getClass().getResourceAsStream("/DejaVuSans.ttf")) {
      var font = PDType0Font.load(doc, stream);
      var rows = new ArrayList<String>();
      for (String field :
          List.of(
              "SweetBakery   /   HÓA ĐƠN #" + id,
              d.getNgayDat() + " · " + d.getTrangThai(),
              d.getKhachHang().getHoTen(),
              d.getDiaChiGiaoHang(),
              "",
              d.getChiTiet(),
              "",
              "Tổng cộng: " + d.getTongTien() + " VND")) {
        var row = new StringBuilder();
        float width = 0;
        for (int cp : field.codePoints().toArray()) {
          String s = Character.isISOControl(cp) ? " " : Character.toString(cp);
          float w;
          try {
            w = font.getStringWidth(s);
          } catch (IllegalArgumentException e) {
            s = "?";
            w = font.getStringWidth(s);
          }
          if (width + w > 42000) {
            rows.add(row.toString());
            row.setLength(0);
            width = 0;
          }
          row.append(s);
          width += w;
        }
        rows.add(row.toString());
      }
      for (int i = 0; i < rows.size(); i += 35) {
        var page = new PDPage();
        doc.addPage(page);
        try (var content = new PDPageContentStream(doc, page)) {
          content.beginText();
          content.newLineAtOffset(48, 730);
          content.setLeading(19);
          for (int k = i; k < Math.min(i + 35, rows.size()); k++) {
            content.setFont(font, k == 0 ? 17 : 11);
            content.showText(rows.get(k));
            content.newLine();
          }
          content.endText();
        }
      }
      doc.save(out);
      return ResponseEntity.ok()
          .header("Content-Disposition", "attachment; filename=SweetBakery-" + id + ".pdf")
          .body(out.toByteArray());
    }
  }
}
