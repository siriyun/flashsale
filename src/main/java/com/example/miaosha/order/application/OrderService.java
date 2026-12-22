package com.example.miaosha.order.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.seckill.application.SeckillStrategy;
import com.example.miaosha.seckill.domain.ActivityRepository;
import com.example.miaosha.seckill.domain.RequestRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {
  private final OrderRepository orders;
  private final OrderQueries queries;
  private final ActivityRepository inventory;
  private final RequestRepository requests;
  private final SeckillStrategy reservations;

  @Transactional
  public void close(long id) {
    var order = orders.forClosing(id);
    if (order == null || !order.canClose(System.currentTimeMillis()) || orders.close(id) == 0)
      return;
    inventory.restoreStock(order.activityId());
    requests.removeClaim(id);
    reservations.cancel(id);
  }

  public OrderView detail(long id, long user) {
    return found(queries.detail(id, user));
  }

  public List<OrderView> list(
      boolean merchant, long owner, String status, Long activity, int page, int size) {
    return queries.list(merchant, owner, status, activity, size, offset(page, size));
  }

  public Sales sales(long activity, long merchant) {
    return queries.sales(activity, merchant);
  }
}
