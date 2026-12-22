package com.example.miaosha;

import static org.junit.jupiter.api.Assertions.*;

import com.example.miaosha.common.BusinessException;
import com.example.miaosha.order.domain.Order;
import com.example.miaosha.seckill.domain.Activity;
import com.example.miaosha.voucher.domain.Entitlement;
import com.example.miaosha.voucher.domain.Voucher;
import org.junit.jupiter.api.Test;

class DomainTest {
  @Test
  void activityWindowIsHalfOpen() {
    var activity = Activity.draft(1, 2, 100, 200, 1, 99);
    assertThrows(BusinessException.class, () -> activity.checkWindow(99));
    activity.checkWindow(100);
    activity.checkWindow(199);
    assertThrows(BusinessException.class, () -> activity.checkWindow(200));
    assertThrows(BusinessException.class, () -> Activity.draft(1, 2, 100, 100, 1, 99));
  }

  @Test
  void unpaidOrderCanOnlyBeClosedFromTheDeadline() {
    var pending = new Order(5, 1, Order.State.PENDING, 200);
    assertTrue(pending.requiresPayment(199));
    assertFalse(pending.canClose(199));
    assertTrue(pending.canClose(200));
    assertEquals(
        "TIMEOUT",
        assertThrows(BusinessException.class, () -> pending.requiresPayment(200)).getMessage());
  }

  @Test
  void repeatedPaymentNeverChargesAgain() {
    for (var status :
        new Order.State[] {Order.State.PAID, Order.State.USED, Order.State.REFUNDED}) {
      var order = new Order(5, 1, status, 200);
      assertFalse(order.requiresPayment(100));
      assertFalse(order.canClose(201));
    }
    var closed = new Order(5, 1, Order.State.CLOSED, 200);
    assertThrows(BusinessException.class, () -> closed.requiresPayment(201));
  }

  @Test
  void redemptionAndRefundDoNotOverlap() {
    var v = Voucher.issue(5, 6, new Entitlement(3, 7, 10), 100);
    assertEquals(10100, v.expiresAt());
    assertFalse(v.redeemableBy(8, 100));
    assertTrue(v.redeemableBy(7, 10099));
    assertFalse(v.dueForRefund(10099));
    assertFalse(v.redeemableBy(7, 10100));
    assertTrue(v.dueForRefund(10100));
    for (var state : new Voucher.State[] {Voucher.State.USED, Voucher.State.EXPIRED}) {
      var consumed = new Voucher(5, 6, 3, 7, v.code(), state, v.expiresAt());
      assertFalse(consumed.redeemableBy(7, 100));
      assertFalse(consumed.dueForRefund(10100));
    }
  }
}
