package com.example.miaosha.seckill.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.messaging.Outbox;
import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.seckill.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderPlacement {
  private final RequestRepository requests;
  private final ActivityRepository activities;
  private final OrderRepository orders;
  private final Outbox outbox;

  @Value("${PAY_SECONDS:900}")
  private int paySeconds;

  @Transactional
  public void fromQueue(long id) {
    RequestState state = found(requests.lock(id));
    if (state.processing()) create(state.purchase());
  }

  // A unique request ID makes message redelivery a no-op, even after cancellation.
  @Transactional
  public void fromReservation(Purchase purchase, boolean ownsReservation) {
    long id = purchase.id();
    if (requests.register(purchase, System.currentTimeMillis()) == 0) return;
    if (!ownsReservation
        || requests.claim(purchase) == 0
        || activities.deductReserved(purchase.activityId()) == 0) {
      requests.removeClaim(id);
      requests.releasing(id);
      outbox.schedule("release", id, System.currentTimeMillis());
      return;
    }
    create(purchase);
  }

  private void create(Purchase purchase) {
    long now = System.currentTimeMillis(), deadline = now + 1000L * paySeconds;
    require(
        orders.place(purchase.id(), purchase.activityId(), purchase.userId(), now, deadline) == 1,
        "NOT_FOUND");
    requests.success(purchase.id());
    outbox.schedule("close", purchase.id(), deadline);
  }
}
