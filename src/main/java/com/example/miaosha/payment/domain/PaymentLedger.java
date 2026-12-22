package com.example.miaosha.payment.domain;

public interface PaymentLedger {
  int record(Payment payment);
}
