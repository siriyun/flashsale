package com.example.miaosha.user.service;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.redis.RedisStore;
import com.example.miaosha.user.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrentUser {
  private final HttpServletRequest request;
  private final RedisStore redis;
  private final UserMapper users;
  static final Duration SESSION_TTL = Duration.ofMinutes(30);

  private String token() {
    String header = request.getHeader("Authorization");
    require(header != null && header.startsWith("Bearer "), "LOGIN_REQUIRED");
    return "token:" + header.substring(7);
  }

  public long id() {
    String user = redis.key(token()).getAndExpire(SESSION_TTL);
    require(user != null, "TOKEN_EXPIRED");
    return Long.parseLong(user);
  }

  public long shop() {
    Long shop = users.merchantId(id());
    require(shop != null, "MERCHANT_REQUIRED");
    return shop;
  }

  public void logout() {
    redis.key(token()).delete();
  }
}
