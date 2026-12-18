package com.example.sweetbakery.service;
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
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
@org.springframework.stereotype.Service @RequiredArgsConstructor
public class Mailer {
public boolean senderAvailable(){return sender.getIfAvailable()!=null;}
final org.springframework.beans.factory.ObjectProvider<JavaMailSender> sender;
public String send(String email,String body){
var client=sender.getIfAvailable();if(client==null)return "Chưa cấu hình SMTP.";
var msg=new SimpleMailMessage();msg.setTo(email);msg.setFrom(System.getenv("MAIL_FROM"));msg.setSubject("SweetBakery");msg.setText(body);
try{client.send(msg);return "Đã gửi email.";}catch(MailException ex){return "Không thể gửi email qua SMTP.";}}
}
