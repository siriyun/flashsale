package com.example.miaosha.user.service;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.IdGenerator;
import com.example.miaosha.common.redis.RedisStore;
import com.example.miaosha.user.dto.LoginRequest;
import com.example.miaosha.user.mapper.UserMapper;
import com.example.miaosha.user.vo.Account;
import com.example.miaosha.user.vo.Session;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
  private final IdGenerator ids;
  private final RedisStore redis;
  private final UserMapper users;
  private static final SecureRandom RNG = new SecureRandom();

  @Value("${DEMO:false}")
  private boolean demo;

  public int sendCode(String phone) {
    require(field(phone).matches("1[0-9]{10}"), "INVALID_PHONE");
    require(redis.key("limit:" + phone).setIfAbsent("1", Duration.ofSeconds(30)), "TOO_FAST");
    String code = Integer.toString(RNG.nextInt(900000) + 100000);
    redis.key("otp:" + phone).set(code, Duration.ofMinutes(3));
    if (demo) System.out.println("Demo OTP " + phone + " " + code);
    return 180;
  }

  public Session login(LoginRequest request) {
    String phone = field(request.phone());
    require(field(request.code()).equals(redis.key("otp:" + phone).getAndDelete()), "INVALID_CODE");
    users.register(ids.next(), phone);
    long id = users.idByPhone(phone);
    String token = UUID.randomUUID().toString();
    redis.key("token:" + token).set(Long.toString(id), CurrentUser.SESSION_TTL);
    return new Session(token, (int) CurrentUser.SESSION_TTL.toSeconds(), account(id));
  }

  public Account account(long id) {
    return found(users.account(id));
  }
}
