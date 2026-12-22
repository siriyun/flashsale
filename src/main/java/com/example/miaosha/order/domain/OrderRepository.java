package com.example.miaosha.order.domain;

import java.util.List;

public interface OrderRepository {
  int place(long id, long activity, long user, long now, long deadline);

  Order forPayment(long id, long user);

  Order forClosing(long id);

  int markPaid(long id);

  int markUsed(long id);

  int markRefunded(long id);

  int close(long id);

  List<Long> overdue(long now);

  long deadline(long id);
}
