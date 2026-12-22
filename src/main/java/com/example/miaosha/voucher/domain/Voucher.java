package com.example.miaosha.voucher.domain;

import java.util.UUID;

public record Voucher(
    long id,
    long orderId,
    long userId,
    long merchantId,
    String code,
    State status,
    long expiresAt) {
  public enum State {
    AVAILABLE,
    USED,
    EXPIRED
  }

  public static Voucher issue(long id, long orderId, Entitlement entitlement, long now) {
    return new Voucher(
        id,
        orderId,
        entitlement.userId(),
        entitlement.merchantId(),
        UUID.randomUUID().toString(),
        State.AVAILABLE,
        now + 1000L * entitlement.validSeconds());
  }

  public boolean redeemableBy(long shop, long now) {
    return merchantId == shop && status == State.AVAILABLE && now < expiresAt;
  }

  public boolean dueForRefund(long now) {
    return status == State.AVAILABLE && now >= expiresAt;
  }
}
