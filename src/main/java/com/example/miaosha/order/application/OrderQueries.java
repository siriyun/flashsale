package com.example.miaosha.order.application;

import java.util.List;

public interface OrderQueries {
  OrderView detail(long id, long user);

  List<OrderView> list(
      boolean merchant, long owner, String status, Long activityId, int size, int offset);

  Sales sales(long activity, long merchant);
}
