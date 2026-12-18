package com.example.sweetbakery.config;

import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
@RequiredArgsConstructor
public class Security implements WebMvcConfigurer {
  final KhachHangRepository users;
  final com.example.sweetbakery.service.Carts carts;

  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/uploads/**")
        .addResourceLocations(
            java.nio.file.Path.of("data/uploads")
                .toAbsolutePath()
                .toUri()
                .toString()
                .replaceAll("/?$", "/"));
  }

  @Bean
  UserDetailsService details() {
    return email -> {
      var u =
          users
              .findByEmailIgnoreCase(email.trim())
              .orElseThrow(() -> new UsernameNotFoundException("Email"));
      return User.withUsername(u.getEmail())
          .password(u.getMatKhau())
          .roles(u.admin() ? "ADMIN" : "USER")
          .accountLocked(Boolean.TRUE.equals(u.locked))
          .build();
    };
  }

  @Bean
  SecurityFilterChain chain(HttpSecurity h) throws Exception {
    return h.authorizeHttpRequests(
            a ->
                a.requestMatchers("/admin", "/admin/**", "/api/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/tai-khoan/**", "/thanh-toan", "/don-hang-thanh-cong")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            errors ->
                errors.authenticationEntryPoint(
                    (req, res, e) -> {
                      if (req.getRequestURI().startsWith(req.getContextPath() + "/api/")) {
                        res.setStatus(401);
                        res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"Unauthorized\"}");
                      } else res.sendRedirect(req.getContextPath() + "/dang-nhap");
                    }))
        .formLogin(
            f ->
                f.loginPage("/dang-nhap")
                    .usernameParameter("email")
                    .passwordParameter("matKhau")
                    .successHandler(
                        (req, res, auth) -> {
                          var s = req.getSession();
                          s.removeAttribute("khachHangId");
                          s.removeAttribute("donHangVuaDat");
                          carts.merge(
                              s, users.findByEmailIgnoreCase(auth.getName()).orElseThrow().getId());
                          res.sendRedirect("/");
                        }))
        .logout(l -> l.logoutUrl("/dang-xuat").logoutSuccessUrl("/"))
        .build();
  }

  public void addInterceptors(InterceptorRegistry r) {
    r.addInterceptor(
            new org.springframework.web.servlet.HandlerInterceptor() {
              public boolean preHandle(
                  HttpServletRequest req, HttpServletResponse res, Object handler)
                  throws Exception {
                // A long catalog can flush the response before the first POST form.
                // Resolve Spring's deferred CSRF token while a session can still be created.
                if (handler instanceof org.springframework.web.method.HandlerMethod
                    && req.getAttribute("_csrf")
                        instanceof org.springframework.security.web.csrf.CsrfToken token)
                  token.getToken();
                if (req.getUserPrincipal() == null) return true;
                var u = users.findByEmailIgnoreCase(req.getRemoteUser()).orElseThrow();
                var s = req.getSession();
                if (Boolean.TRUE.equals(u.locked)
                    || u.admin() != req.isUserInRole("ADMIN")
                    || !Objects.equals(s.getAttribute("revision"), u.revision)
                        && s.getAttribute("khachHangId") != null) {
                  s.invalidate();
                  res.sendRedirect("/dang-nhap");
                  return false;
                }
                s.setAttribute("khachHangId", u.getId());
                s.setAttribute("revision", u.revision);
                s.setAttribute("khachHangTen", u.getHoTen());
                s.setAttribute("admin", u.admin());
                return true;
              }
            })
        .excludePathPatterns("/css/**", "/error");
  }

  @Bean
  @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
      name = "bakery.bootstrap",
      matchIfMissing = true)
  org.springframework.boot.CommandLineRunner bootstrap(
      org.springframework.security.crypto.password.PasswordEncoder encoder) {
    return args -> {
      String email = System.getenv("ADMIN_EMAIL"), pass = System.getenv("ADMIN_PASSWORD");
      if (email != null
          && pass != null
          && pass.length() >= 12
          && !email.isBlank()
          && !pass.isBlank()
          && pass.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
          && !users.existsByEmailIgnoreCase(email)) {
        var u = new KhachHang();
        u.setEmail(email);
        u.setHoTen("Quản trị");
        u.setSoDienThoai("");
        u.setMatKhau(encoder.encode(pass));
        u.manager = true;
        users.save(u);
      }
    };
  }
}
