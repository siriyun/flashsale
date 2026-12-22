package com.example.miaosha.user.controller;

import com.example.miaosha.common.SaleMode;
import com.example.miaosha.user.dto.LoginRequest;
import com.example.miaosha.user.service.AuthService;
import com.example.miaosha.user.service.CurrentUser;
import com.example.miaosha.user.vo.Account;
import com.example.miaosha.user.vo.Session;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
  private final CurrentUser user;
  private final AuthService service;
  private final SaleMode mode;

  @GetMapping("/health")
  public Map<String, String> health() {
    return Map.of("mode", mode.label(), "node", System.getenv().getOrDefault("HOSTNAME", "local"));
  }

  @PostMapping("/auth/code")
  public Map<String, Integer> code(@RequestBody LoginRequest body) {
    return Map.of("expiresIn", service.sendCode(body.phone()));
  }

  @PostMapping("/auth/login")
  public Session login(@RequestBody LoginRequest body) {
    return service.login(body);
  }

  @GetMapping("/auth/me")
  public Account me() {
    return service.account(user.id());
  }

  @PostMapping("/auth/logout")
  public void logout() {
    user.logout();
  }
}
