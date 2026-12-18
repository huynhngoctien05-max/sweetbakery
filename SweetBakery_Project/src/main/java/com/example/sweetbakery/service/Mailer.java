package com.example.sweetbakery.service;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class Mailer {
  public boolean senderAvailable() {
    return sender.getIfAvailable() != null;
  }

  final org.springframework.beans.factory.ObjectProvider<JavaMailSender> sender;

  public String send(String email, String body) {
    var client = sender.getIfAvailable();
    if (client == null) return "Chưa cấu hình SMTP.";
    var msg = new SimpleMailMessage();
    msg.setTo(email);
    String from = System.getenv("MAIL_FROM");
    if (from != null && !from.isBlank()) msg.setFrom(from);
    msg.setSubject("SweetBakery");
    msg.setText(body);
    try {
      client.send(msg);
      return "Đã gửi email.";
    } catch (MailException ex) {
      return "Không thể gửi email qua SMTP.";
    }
  }
}
