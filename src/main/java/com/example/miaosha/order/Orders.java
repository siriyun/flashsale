package com.example.miaosha.order;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.auth.Auth;
import com.example.miaosha.common.Core;
import com.example.miaosha.payment.Settlement;
import com.example.miaosha.voucher.Wallet;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class Orders {
  private final Core c;
  private final JdbcTemplate db;
  private final Auth auth;
  private final Wallet wallet;
  private final Settlement settlement;

  public void close(long id) {
    c.tx.executeWithoutResult(
        s -> {
          if (db.update(
                  "update voucher_order set status='CLOSED' where id=? and status='PENDING' and"
                      + " pay_deadline<=?",
                  id,
                  now())
              == 0) return;
          long a =
              db.queryForObject("select activity_id from voucher_order where id=?", Long.class, id);
          db.update(
              "update seckill_activity set available_stock=available_stock+1,version=version+1"
                  + " where id=?",
              a);
          db.update("delete from purchase_slot where request_id=?", id);
          if (!c.base) c.event("release", id, now());
        });
  }

  @PostMapping("/me/orders/{id}/mock-pay")
  public Object pay(@PathVariable long id, @RequestBody Map<String, String> m) {
    long u = auth.user();
    return c.tx.execute(
        s -> {
          var order =
              c.one(
                  "select status,pay_deadline from voucher_order where id=? and user_id=? for"
                      + " update",
                  id,
                  u);
          if (!"PENDING".equals(order.get("status"))) {
            require(!"CLOSED".equals(order.get("status")), "ORDER_CLOSED");
            return c.one(
                "select cast(id as char) voucherId from user_voucher where order_id=?", id);
          }
          require(now() < (long) order.get("pay_deadline"), "TIMEOUT");
          require("true".equals(field(m, "success")), "PAY_FAILED");
          db.update("update voucher_order set status='PAID' where id=?", id);
          settlement.record(id, "PAY");
          return Map.of("voucherId", "" + wallet.issue(id));
        });
  }

  private static final String SELECT =
      "select cast(id as char) id,cast(activity_id as char)"
          + " activityId,status,price_cents,pay_deadline,created_at from voucher_order where ";

  @GetMapping("/me/orders/{id}")
  public Object detail(@PathVariable long id) {
    return c.one(SELECT + "id=? and user_id=?", id, auth.user());
  }

  @GetMapping({"/me/orders", "/merchant/orders"})
  public Object list(
      jakarta.servlet.http.HttpServletRequest req,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long activityId,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size) {
    boolean merchant = req.getRequestURI().contains("/merchant/");
    require(page > 0 && page < 100000 && size > 0 && size <= 100, "BAD_PAGE");
    return db.queryForList(
        SELECT
            + (merchant ? "merchant_id" : "user_id")
            + "=? and (? is null or status=?) and (? is null or activity_id=?) order by id desc"
            + " limit ? offset ?",
        merchant ? auth.shop() : auth.user(),
        status,
        status,
        activityId,
        activityId,
        size,
        (page - 1) * size);
  }

  @GetMapping("/merchant/activities/{id}/sales")
  public Object sales(@PathVariable long id) {
    return c.one(
        "select count(*) orders,coalesce(sum(status in ('PAID','USED','REFUNDED')),0)"
            + " paid,coalesce(sum(status='USED'),0) redeemed,coalesce(sum(status='REFUNDED'),0)"
            + " refunded,coalesce(sum(if(status in ('PAID','USED'),price_cents,0)),0) netCents from"
            + " voucher_order where activity_id=? and merchant_id=?",
        id,
        auth.shop());
  }
}
