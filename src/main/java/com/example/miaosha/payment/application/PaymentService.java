package com.example.miaosha.payment.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.payment.domain.Payment;
import com.example.miaosha.payment.domain.PaymentLedger;
import com.example.miaosha.voucher.application.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {
  private final OrderRepository orders;
  private final VoucherService vouchers;
  private final PaymentLedger ledger;

  @Transactional
  public long pay(long id, long user, String success) {
    var order = found(orders.forPayment(id, user));
    long now = System.currentTimeMillis();
    if (!order.requiresPayment(now)) return vouchers.issuedToOrder(id);
    require("true".equals(field(success)), "PAY_FAILED");
    require(orders.markPaid(id) == 1, "ORDER_CLOSED");
    ledger.record(Payment.charge(id, now));
    return vouchers.issue(id);
  }
}
