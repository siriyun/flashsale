package com.example.miaosha.voucher.domain;

import java.util.List;

public interface VoucherRepository {
  Entitlement entitlement(long orderId);

  Long issuedToOrder(long orderId);

  int issue(Voucher voucher);

  Voucher lockByCode(String code);

  Voucher lock(long id);

  int expire(long id, long now);

  int redeem(long id, long now);

  List<Long> overdue(long now);

  long expiry(long id);
}
