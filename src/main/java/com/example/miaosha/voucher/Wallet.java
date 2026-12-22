package com.example.miaosha.voucher;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.auth.Auth;
import com.example.miaosha.common.Core;
import com.example.miaosha.payment.Settlement;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class Wallet {
  private final Core c;
  private final JdbcTemplate db;
  private final Auth auth;
  private final Settlement settlement;

  public long issue(long order) {
    var r =
        c.one(
            "select o.user_id,o.merchant_id,v.valid_seconds from voucher_order o join"
                + " seckill_activity a on o.activity_id=a.id join voucher_template v on"
                + " v.id=a.template_id where o.id=?",
            order);
    long id = c.id(), expiry = now() + 1000L * (int) r.get("valid_seconds");
    db.update(
        "insert into user_voucher values(?,?,?,?,?,'AVAILABLE',?,null)",
        id,
        order,
        r.get("user_id"),
        r.get("merchant_id"),
        UUID.randomUUID().toString(),
        expiry);
    c.event("expire", id, expiry);
    return id;
  }

  public void expire(long id) {
    c.tx.executeWithoutResult(
        s -> {
          if (db.update(
                  "update user_voucher set status='EXPIRED' where id=? and status='AVAILABLE' and"
                      + " expires_at<=?",
                  id,
                  now())
              == 0) return;
          long order =
              db.queryForObject("select order_id from user_voucher where id=?", Long.class, id);
          db.update("update voucher_order set status='REFUNDED' where id=?", order);
          settlement.record(order, "REFUND");
        });
  }

  @PostMapping("/merchant/redemptions")
  public void use(@RequestBody Map<String, String> m) {
    long shop = auth.shop();
    String code = field(m, "code");
    c.tx.executeWithoutResult(
        s -> {
          long t = now();
          require(
              db.update(
                      "update user_voucher set status='USED',used_at=? where merchant_id=? and"
                          + " code=? and status='AVAILABLE' and expires_at>?",
                      t,
                      shop,
                      code,
                      t)
                  == 1,
              "NOT_REDEEMABLE");
          db.update(
              "update voucher_order set status='USED' where id=(select order_id from user_voucher"
                  + " where code=?)",
              code);
        });
  }

  @GetMapping("/me/vouchers")
  public Object list(@RequestParam(required = false) String status) {
    return db.queryForList(
        "select cast(id as char) id,status,expires_at from user_voucher where user_id=? and (? is"
            + " null or status=?) order by id desc",
        auth.user(),
        status,
        status);
  }

  @GetMapping("/me/vouchers/{id}")
  public Object detail(@PathVariable long id) {
    return c.one(
        "select cast(id as char) id,status,expires_at,if(status='AVAILABLE' and"
            + " expires_at>?,code,null) code from user_voucher where id=? and user_id=?",
        now(),
        id,
        auth.user());
  }
}
