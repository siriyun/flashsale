package com.example.miaosha.seckill.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.BusinessException;
import com.example.miaosha.messaging.Outbox;
import com.example.miaosha.seckill.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("optimized")
@RequiredArgsConstructor
public class OptimizedSeckillStrategy implements SeckillStrategy {
  private final ReservationStore reservations;
  private final Outbox outbox;

  @Override
  public Admission submit(Purchase purchase) {
    String result = reservations.reserve(purchase);
    if ("OK".equals(result)) return Admission.accepted(purchase);
    if (Character.isDigit(result.charAt(0))) return Admission.duplicate(Long.parseLong(result));
    throw new BusinessException(result);
  }

  @Override
  public void publish(Activity activity) {
    reservations.initialize(activity);
  }

  @Override
  public boolean pending(long id, long user) {
    return reservations.pending(id, user);
  }

  @Override
  public void cancel(long requestId) {
    outbox.schedule("release", requestId, System.currentTimeMillis());
  }
}
