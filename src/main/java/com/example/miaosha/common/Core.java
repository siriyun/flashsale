package com.example.miaosha.common;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;
import org.redisson.Redisson;
import org.redisson.api.*;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Component
@EnableScheduling
@org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
public class Core {
  public final JdbcTemplate db;
  public final TransactionTemplate tx;
  public final RedissonClient redis;
  public final boolean base = "baseline".equals(System.getenv("SPRING_PROFILES_ACTIVE"));
  public final String mode = base ? "baseline" : "optimized";

  public Core(JdbcTemplate db, TransactionTemplate tx, @Value("${spring.data.redis.url}") String redisUrl) {
    this.db = db;
    this.tx = tx;
    Config cfg = new Config();
    cfg.setCodec(StringCodec.INSTANCE);
    cfg.useSingleServer().setAddress(redisUrl);
    redis = Redisson.create(cfg);
  }

  @PreDestroy
  public void stop() {
    redis.shutdown();
  }

  @jakarta.annotation.PostConstruct
  void recoverIds() {
    Long high =
        db.queryForObject(
            """
            select greatest(1000000000000000,
              coalesce((select max(id) from app_user),0),
              coalesce((select max(id) from voucher_template),0),
              coalesce((select max(id) from seckill_activity),0),
              coalesce((select max(id) from seckill_request),0),
              coalesce((select max(id) from user_voucher),0))
            """,
            Long.class);
    lua(
        "local n=tonumber(redis.call('get',KEYS[1]) or '0');if n<tonumber(ARGV[1]) then"
            + " redis.call('set',KEYS[1],ARGV[1]) end;return 'ok'",
        List.of("sale:ids"),
        "" + (high - 1000000000000000L));
  }

  public long id() {
    return 1000000000000000L + redis.getAtomicLong("sale:ids").incrementAndGet();
  }

  public static long now() {
    return System.currentTimeMillis();
  }

  public static void require(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, error);
  }

  public static String field(Map<String, String> m, String k) {
    String v = m.get(k);
    if (v == null || v.isBlank() || v.length() > 100) throw new IllegalArgumentException(k);
    return v;
  }

  public static int positive(Map<String, String> m, String k) {
    int v = Integer.parseInt(field(m, k));
    if (v <= 0) throw new IllegalArgumentException(k);
    return v;
  }

  public Map<String, Object> one(String sql, Object... args) {
    var rows = db.queryForList(sql, args);
    if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
    return rows.getFirst();
  }

  public RBucket<String> key(String k) {
    return redis.getBucket(k);
  }

  public String lua(String script, List<Object> keys, Object... args) {
    return redis
        .getScript()
        .eval(RScript.Mode.READ_WRITE, script, RScript.ReturnType.VALUE, keys, args);
  }

  public static String script(String path) {
    try {
      return new ClassPathResource("lua/" + path + ".lua")
          .getContentAsString(StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public void event(String kind, long id, long due) {
    db.update("insert ignore into outbox_event(id,due_at) values(?,?)", kind + ":" + id, due);
  }

  public <T> T locked(String key, Supplier<T> fn) {
    var lock = redis.getLock("lock:" + key);
    lock.lock();
    try {
      return fn.get();
    } finally {
      lock.unlock();
    }
  }
}
