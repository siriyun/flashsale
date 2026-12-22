package com.example.miaosha.order.domain;

import static com.example.miaosha.common.Checks.require;

/** The order is locked while deciding whether to take payment or return the existing voucher. */
public record Order(long id, long activityId, State status, long deadline) {
  public enum State {
    PENDING,
    PAID,
    CLOSED,
    USED,
    REFUNDED
  }

  public boolean requiresPayment(long now) {
    require(status != State.CLOSED, "ORDER_CLOSED");
    if (status != State.PENDING) return false;
    require(now < deadline, "TIMEOUT");
    return true;
  }

  public boolean canClose(long now) {
    return status == State.PENDING && now >= deadline;
  }
}
