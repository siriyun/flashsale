package com.example.miaosha.payment.domain;

public record Payment(long orderId, Kind kind, long completedAt) {
  public enum Kind {
    PAY,
    REFUND
  }

  public static Payment charge(long order, long now) {
    return new Payment(order, Kind.PAY, now);
  }

  public static Payment refund(long order, long now) {
    return new Payment(order, Kind.REFUND, now);
  }
}
