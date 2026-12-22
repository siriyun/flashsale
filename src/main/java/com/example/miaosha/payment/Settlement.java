package com.example.miaosha.payment;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.common.Core;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;

@Component
@RequiredArgsConstructor
public class Settlement {
  private final Core c;
  private final JdbcTemplate db;

  public void record(long id, String type) {
    db.update(
        "insert into payment_record select id,?,price_cents,? from voucher_order where id=?",
        type,
        now(),
        id);
  }
}
