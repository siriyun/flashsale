package com.example.miaosha.merchant;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.auth.Auth;
import com.example.miaosha.common.Core;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class Catalog {
  private final Core c;
  private final JdbcTemplate db;
  private final Auth auth;
  private final ObjectMapper json;
  private final ExecutorService pool = Executors.newFixedThreadPool(3);

  private Object cache(String name, Supplier<Object> loader) {
    if (c.base) return loader.get();
    String version = c.key("catalog-version").get();
    if (version == null) {
      c.key("catalog-version").setIfAbsent("1");
      version = c.key("catalog-version").get();
    }
    String key = "catalog:" + version + ":" + name;
    String hit = c.key(key).get();
    if (hit == null)
      hit =
          c.locked(
              key,
              () -> {
                String existing = c.key(key).get();
                if (existing != null) return existing;
                String value = encode(loader);
                c.key(key)
                    .set(
                        value,
                        Duration.ofSeconds(
                            value.endsWith("|null")
                                ? 30
                                : 300 + ThreadLocalRandom.current().nextInt(120)));
                return value;
              });
    int pos = hit.indexOf('|');
    if (Long.parseLong(hit.substring(0, pos)) < now()) {
      String ticket = UUID.randomUUID().toString();
      String lock = key + ":rebuild";
      if (c.key(lock).setIfAbsent(ticket, Duration.ofSeconds(15)))
        pool.submit(
            () -> {
              String value = encode(loader);
              c.lua(
                  "if redis.call('get',KEYS[1])==ARGV[1] and redis.call('get',KEYS[2])==ARGV[2]"
                      + " then redis.call('set',KEYS[3],ARGV[3],'EX',330);redis.call('del',KEYS[1])"
                      + " end",
                  List.of(lock, "catalog-version", key),
                  ticket,
                  key.split(":")[1],
                  value);
            });
    }
    return json.readValue(hit.substring(pos + 1), Object.class);
  }

  private String encode(Supplier<Object> loader) {
    return (now() + 60000) + "|" + json.writeValueAsString(loader.get());
  }

  @jakarta.annotation.PreDestroy
  void shutdown() {
    pool.shutdown();
  }

  @GetMapping("/merchants")
  public Object list(
      @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
    require(page > 0 && page < 100000 && size > 0 && size <= 100, "BAD_PAGE");

    return cache(
        page + "-" + size,
        () ->
            db.queryForList(
                "select id,name,address from merchant order by id limit ? offset ?",
                size,
                (page - 1) * size));
  }

  @GetMapping("/merchants/{id}")
  public Object detail(@PathVariable long id) {

    Object result =
        cache(
            "" + id,
            () ->
                db.queryForList("select id,name,address from merchant where id=?", id).stream()
                    .findFirst()
                    .orElse(null));
    if (result == null)
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.NOT_FOUND, "MERCHANT_MISSING");
    return result;
  }

  @PatchMapping("/merchant/profile")
  public void edit(@RequestBody Map<String, String> m) {
    db.update(
        "update merchant set name=?,address=? where id=?",
        field(m, "name"),
        field(m, "address"),
        auth.shop());
    c.redis.getAtomicLong("catalog-version").incrementAndGet();
  }

  @PostMapping("/merchant/vouchers")
  public Object create(@RequestBody Map<String, String> m) {
    long id = c.id();
    int face = positive(m, "faceCents"), price = positive(m, "priceCents");
    require(price <= face, "BAD_PRICE");
    db.update(
        "insert into voucher_template values(?,?,?,?,?,?,null)",
        id,
        auth.shop(),
        field(m, "title"),
        face,
        price,
        positive(m, "validSeconds"));
    return Map.of("id", "" + id);
  }

  @PostMapping("/merchant/activities")
  public Object activity(@RequestBody Map<String, String> m) {
    long template = Long.parseLong(field(m, "templateId")),
        id = c.id(),
        start = Long.parseLong(field(m, "startsAt")),
        end = Long.parseLong(field(m, "endsAt"));
    int stock = positive(m, "stock");
    require(end > start && end > now(), "BAD_WINDOW");
    c.one("select id from voucher_template where id=? and merchant_id=?", template, auth.shop());
    db.update(
        "insert into seckill_activity values(?,?,?,?,?,?,0,null)",
        id,
        template,
        start,
        end,
        stock,
        stock);
    return Map.of("id", "" + id);
  }

  @PostMapping("/merchant/activities/{id}/publish")
  public void publish(@PathVariable long id) {
    long shop = auth.shop();
    c.tx.executeWithoutResult(
        s -> {
          var a =
              c.one(
                  "select a.* from seckill_activity a join voucher_template v on a.template_id=v.id"
                      + " where a.id=? and merchant_id=? for update",
                  id,
                  shop);
          if (a.get("mode") != null) return;
          Object t = a.get("template_id");
          if (db.update(
                  "update voucher_template set published_at=? where id=? and published_at is null",
                  now(),
                  t)
              > 0) c.event("news", (long) t, now());
          if (!c.base)
            c.lua(
                "redis.call('hset',KEYS[1],'stock',ARGV[1],'start',ARGV[2],'end',ARGV[3]);return"
                    + " 'OK'",
                List.of("sale:" + id),
                "" + a.get("total_stock"),
                "" + a.get("starts_at"),
                "" + a.get("ends_at"));
          db.update("update seckill_activity set mode=? where id=?", c.mode, id);
        });
  }

  private static final String VIEW =
      "select cast(a.id as char) activityId,cast(v.id as char)"
          + " templateId,title,price_cents,face_cents,starts_at,ends_at,available_stock,valid_seconds"
          + " from seckill_activity a join voucher_template v on v.id=a.template_id where mode=?"
          + " and ";

  @GetMapping("/activities/{id}")
  public Object view(@PathVariable long id) {
    return c.one(VIEW + "a.id=?", c.mode, id);
  }

  @GetMapping("/merchants/{id}/vouchers")
  public Object vouchers(@PathVariable long id) {
    return db.queryForList(VIEW + "merchant_id=?", c.mode, id);
  }
}
