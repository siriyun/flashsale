package com.example.miaosha.seckill;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.auth.Auth;
import com.example.miaosha.common.Core;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FlashSale {
  private final Core c;
  private final JdbcTemplate db;
  private final Auth auth;
  private final BlockingQueue<Long> queue = new ArrayBlockingQueue<>(4096);
  private final String reserve = script("reserve"), release = script("release");
  private final int timeout = Integer.parseInt(System.getenv().getOrDefault("PAY_SECONDS", "900"));

  @PostMapping("/seckill/{activity}")
  public ResponseEntity<?> submit(@PathVariable long activity) {
    long u = auth.user(), id = c.id();
    String result =
        c.base
            ? baseline(activity, u, id)
            : c.lua(
                reserve,
                List.of("sale:" + activity, "pending:" + id, "dispatch"),
                "" + now(),
                "" + u,
                "" + id,
                id + ":" + activity + ":" + u);
    if (!result.equals("OK")) {
      if (Character.isDigit(result.charAt(0)))
        return ResponseEntity.status(409).body(Map.of("error", "DUPLICATE", "requestId", result));
      require(false, result);
    }
    return ResponseEntity.accepted().body(Map.of("requestId", "" + id, "status", "PROCESSING"));
  }

  // The comparison mode serializes admission inside one JVM. Never deploy this mode with replicas.
  private synchronized String baseline(long a, long u, long id) {
    var result =
        c.tx.execute(
            s -> {
              var row = c.one("select * from seckill_activity where id=? and mode='baseline'", a);
              require(now() >= (long) row.get("starts_at"), "NOT_STARTED");
              require(now() < (long) row.get("ends_at"), "ENDED");
              var old =
                  db.queryForList(
                      "select request_id from purchase_slot where activity_id=? and user_id=?",
                      Long.class,
                      a,
                      u);
              if (!old.isEmpty()) return old.getFirst().toString();
              require(queue.remainingCapacity() > 0, "BUSY");
              require(
                  db.update(
                          "update seckill_activity set"
                              + " version=version+1,available_stock=available_stock-1 where id=?"
                              + " and version=? and available_stock>0",
                          a,
                          row.get("version"))
                      == 1,
                  "SOLD_OUT");
              db.update("insert into purchase_slot values(?,?,?)", a, u, id);
              db.update(
                  "insert into seckill_request values(?,?,?,'PROCESSING',?,null)", id, a, u, now());
              return "OK";
            });
    if (result.equals("OK")) queue.offer(id);
    return result;
  }

  @Scheduled(fixedDelay = 20)
  public void drain() {
    if (!c.base) return;
    for (int i = 0; i < 100; i++) {
      Long id = queue.poll();
      if (id == null) return;
      c.tx.executeWithoutResult(
          s -> {
            var r = c.one("select * from seckill_request where id=? for update", id);
            if ("PROCESSING".equals(r.get("status")))
              create(id, (long) r.get("activity_id"), (long) r.get("user_id"));
          });
    }
  }

  @Scheduled(fixedDelay = 3000)
  public void recover() {
    if (c.base && queue.isEmpty())
      db.queryForList(
              "select id from seckill_request where status='PROCESSING' and created_at<? limit 500",
              Long.class,
              now() - 3000)
          .forEach(queue::offer);
  }

  public void consume(long id, long a, long u) {
    c.locked(
        "order:" + a + ":" + u,
        () ->
            c.tx.execute(
                s -> {
                  if (db.update(
                          "insert ignore into seckill_request values(?,?,?,'PROCESSING',?,null)",
                          id,
                          a,
                          u,
                          now())
                      == 0) return false;
                  boolean owns =
                      ("" + id)
                          .equals(
                              c.lua(
                                  "return redis.call('hget',KEYS[1],ARGV[1])",
                                  List.of("sale:" + a),
                                  "" + u));
                  if (!owns
                      || db.update("insert ignore into purchase_slot values(?,?,?)", a, u, id) == 0
                      || db.update(
                              "update seckill_activity set available_stock=available_stock-1 where"
                                  + " id=? and available_stock>0 and mode='optimized'",
                              a)
                          == 0) {
                    db.update("delete from purchase_slot where request_id=?", id);
                    db.update(
                        "update seckill_request set"
                            + " status='RELEASING',reason='RESERVATION_CONFLICT' where id=?",
                        id);
                    c.event("release", id, now());
                    return false;
                  }
                  create(id, a, u);
                  return true;
                }));
    c.key("pending:" + id).delete();
    c.redis.getScoredSortedSet("dispatch").remove(id + ":" + a + ":" + u);
  }

  // Both paths share the order transaction. The request ID also identifies its one order.
  private void create(long id, long a, long u) {
    long t = now(), deadline = t + timeout * 1000L;
    db.update(
        "insert into voucher_order select ?,a.id,?,v.merchant_id,v.price_cents,'PENDING',?,? from"
            + " seckill_activity a join voucher_template v on a.template_id=v.id where a.id=?",
        id,
        u,
        t,
        deadline,
        a);
    db.update("update seckill_request set status='SUCCESS' where id=?", id);
    c.event("close", id, deadline);
  }

  public void restore(long id) {
    var r = c.one("select * from seckill_request where id=?", id);
    c.lua(release, List.of("sale:" + r.get("activity_id")), "" + r.get("user_id"), "" + id);
    db.update("update seckill_request set status='FAILED' where id=? and status='RELEASING'", id);
  }

  @GetMapping("/seckill/result/{id}")
  public Object result(@PathVariable long id) {
    long u = auth.user();
    if (("" + u).equals(c.key("pending:" + id).get())) return Map.of("status", "PROCESSING");
    return c.one(
        "select if(r.status='RELEASING','PROCESSING',r.status) status,reason,cast(o.id as char)"
            + " orderId,pay_deadline payDeadline from seckill_request r left join voucher_order o"
            + " on o.id=r.id where r.id=? and r.user_id=?",
        id,
        u);
  }
}
