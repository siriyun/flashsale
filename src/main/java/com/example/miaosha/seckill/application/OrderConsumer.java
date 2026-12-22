package com.example.miaosha.seckill.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.seckill.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("optimized")
@RequiredArgsConstructor
public class OrderConsumer {
  private final OrderPlacement placement;
  private final ReservationStore reservations;
  private final RequestRepository requests;

  public void consume(Purchase purchase) {
    // Commit inside the distributed lock. Remove the retry entry only after commit.
    reservations.withBuyerLock(
        purchase, () -> placement.fromReservation(purchase, reservations.owns(purchase)));
    reservations.acknowledge(purchase);
  }

  public void restore(long id) {
    reservations.release(found(requests.get(id)).purchase());
    requests.released(id);
  }
}
