package com.example.miaosha.auth;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.common.Core;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class Auth {
  private final Core c;
  private final HttpServletRequest req;
  private static final SecureRandom RNG = new SecureRandom();

  public Auth(Core c, HttpServletRequest req) {
    this.c = c;
    this.req = req;
  }

  private String token() {
    String s = req.getHeader("Authorization");
    if (s == null || !s.startsWith("Bearer "))
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED");
    return "token:" + s.substring(7);
  }

  public long user() {
    String u = c.key(token()).getAndExpire(Duration.ofMinutes(30));
    if (u == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED");
    return Long.parseLong(u);
  }

  public long shop() {
    var ids = c.db.queryForList("select id from merchant where owner_id=?", Long.class, user());
    if (ids.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MERCHANT_REQUIRED");
    return ids.getFirst();
  }

  @GetMapping("/health")
  public Object health() {
    return Map.of("mode", c.mode, "node", System.getenv().getOrDefault("HOSTNAME", "local"));
  }

  @PostMapping("/auth/code")
  public Object code(@RequestBody Map<String, String> m) {
    String p = field(m, "phone");
    require(p.matches("1[0-9]{10}"), "INVALID_PHONE");
    require(c.key("limit:" + p).setIfAbsent("1", Duration.ofSeconds(30)), "TOO_FAST");
    String v = Integer.toString(RNG.nextInt(900000) + 100000);
    c.key("otp:" + p).set(v, Duration.ofMinutes(3));
    if (Boolean.parseBoolean(System.getenv("DEMO"))) System.out.println("Demo OTP " + p + " " + v);
    return Map.of("expiresIn", 180);
  }

  @PostMapping("/auth/login")
  public Object login(@RequestBody Map<String, String> m) {
    String p = field(m, "phone");
    require(field(m, "code").equals(c.key("otp:" + p).getAndDelete()), "INVALID_CODE");
    c.db.update("insert ignore into app_user values(?,?)", c.id(), p);
    long id = c.db.queryForObject("select id from app_user where phone=?", Long.class, p);
    String t = UUID.randomUUID().toString();
    c.key("token:" + t).set("" + id, Duration.ofMinutes(30));
    return Map.of("token", t, "expiresIn", 1800, "account", account(id));
  }

  private Object account(long id) {
    return c.one(
        "select cast(u.id as char) id,phone, m.id merchantId,if(m.id is null,'USER','MERCHANT')"
            + " role from app_user u left join merchant m on u.id=m.owner_id where u.id=?",
        id);
  }

  @GetMapping("/auth/me")
  public Object me() {
    return account(user());
  }

  @PostMapping("/auth/logout")
  public void logout() {
    c.key(token()).delete();
  }

  @RestControllerAdvice
  public static class Errors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> business(ResponseStatusException e) {
      return ResponseEntity.status(e.getStatusCode())
          .body(Map.of("error", String.valueOf(e.getReason())));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<?> invalid() {
      return ResponseEntity.badRequest().body(Map.of("error", "INVALID_ARGUMENT"));
    }
  }
}
