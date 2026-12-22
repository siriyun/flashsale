package com.example.miaosha.voucher.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.IdGenerator;
import com.example.miaosha.messaging.Outbox;
import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.payment.domain.Payment;
import com.example.miaosha.payment.domain.PaymentLedger;
import com.example.miaosha.voucher.domain.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoucherService {
  private final IdGenerator ids;
  private final VoucherRepository vouchers;
  private final VoucherQueries queries;
  private final OrderRepository orders;
  private final PaymentLedger ledger;
  private final Outbox outbox;

  @Transactional(propagation = Propagation.MANDATORY)
  public long issue(long orderId) {
    Voucher voucher =
        Voucher.issue(
            ids.next(), orderId, found(vouchers.entitlement(orderId)), System.currentTimeMillis());
    vouchers.issue(voucher);
    outbox.schedule("expire", voucher.id(), voucher.expiresAt());
    return voucher.id();
  }

  public long issuedToOrder(long orderId) {
    return found(vouchers.issuedToOrder(orderId));
  }

  @Transactional
  public void expire(long id) {
    var voucher = vouchers.lock(id);
    long now = System.currentTimeMillis();
    if (voucher == null || !voucher.dueForRefund(now) || vouchers.expire(id, now) == 0) return;
    require(orders.markRefunded(voucher.orderId()) == 1, "INVALID_ORDER_STATE");
    ledger.record(Payment.refund(voucher.orderId(), now));
  }

  @Transactional
  public void redeem(long merchant, String code) {
    var voucher = vouchers.lockByCode(field(code));
    long now = System.currentTimeMillis();
    require(
        voucher != null
            && voucher.redeemableBy(merchant, now)
            && vouchers.redeem(voucher.id(), now) == 1,
        "NOT_REDEEMABLE");
    require(orders.markUsed(voucher.orderId()) == 1, "INVALID_ORDER_STATE");
  }

  public List<VoucherView> list(long user, String status) {
    return queries.list(user, status);
  }

  public VoucherView detail(long id, long user) {
    return found(queries.detail(id, user, System.currentTimeMillis()));
  }
}
