package com.example.miaosha.seckill.domain;

import static com.example.miaosha.common.Checks.require;

public record Activity(
    long id,
    long templateId,
    long startsAt,
    long endsAt,
    int totalStock,
    int version,
    String mode) {
  public static Activity draft(
      long id, long templateId, long start, long end, int stock, long now) {
    require(end > start && end > now, "BAD_WINDOW");
    if (stock <= 0) throw new IllegalArgumentException("stock");
    return new Activity(id, templateId, start, end, stock, 0, null);
  }

  public boolean published() {
    return mode != null;
  }

  public void checkWindow(long now) {
    require(now >= startsAt, "NOT_STARTED");
    require(now < endsAt, "ENDED");
  }
}
