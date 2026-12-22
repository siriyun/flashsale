package com.example.miaosha.notification;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.auth.Auth;
import com.example.miaosha.common.Core;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class Inbox {
  private final Core c;
  private final JdbcTemplate db;
  private final Auth auth;

  @PutMapping("/me/follows/{id}")
  public void follow(@PathVariable long id) {
    c.one("select id from merchant where id=?", id);
    db.update("insert ignore into merchant_follow values(?,?,?)", auth.user(), id, now());
  }

  @DeleteMapping("/me/follows/{id}")
  public void unfollow(@PathVariable long id) {
    db.update("delete from merchant_follow where user_id=? and merchant_id=?", auth.user(), id);
  }

  @GetMapping("/me/messages")
  public Object messages(
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) Boolean read) {
    require(size > 0 && size <= 100 && page > 0 && page < 100000, "BAD_PAGE");
    return db.queryForList(
        "select * from inbox_message where user_id=? and (? is null or (read_at is not null)=?)"
            + " order by id desc limit ? offset ?",
        auth.user(),
        read,
        read,
        size,
        (page - 1) * size);
  }

  @PatchMapping("/me/messages/{id}/read")
  public void read(@PathVariable long id) {
    db.update(
        "update inbox_message set read_at=coalesce(read_at,?) where user_id=? and id=?",
        now(),
        auth.user(),
        id);
  }

  public void notifyFollowers(long id) {
    db.update(
        "insert ignore into inbox_message(user_id,event_id,merchant_id,title) select"
            + " f.user_id,v.id,v.merchant_id,v.title from voucher_template v join merchant_follow f"
            + " on v.merchant_id=f.merchant_id where v.id=? and f.followed_at<=v.published_at",
        id);
  }
}
