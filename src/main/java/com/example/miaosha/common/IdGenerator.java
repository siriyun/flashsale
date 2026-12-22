package com.example.miaosha.common;

import com.example.miaosha.common.redis.RedisStore;
import jakarta.annotation.PostConstruct;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
@RequiredArgsConstructor
public class IdGenerator {
  private static final long BASE = 1_000_000_000_000_000L;
  private final RedisStore redis;
  private final IdMapper ids;

  @PostConstruct
  void recover() {
    long minimum = ids.highWaterMark() - BASE;
    redis.eval(RedisStore.script("recover-ids"), List.of("sale:ids"), Long.toString(minimum));
  }

  public long next() {
    return BASE + redis.increment("sale:ids");
  }
}
