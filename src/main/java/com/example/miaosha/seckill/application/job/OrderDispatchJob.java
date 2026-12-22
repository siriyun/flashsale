package com.example.miaosha.seckill.application.job;

import com.example.miaosha.messaging.EventPublisher;
import com.example.miaosha.seckill.application.ReservationStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("optimized")
@RequiredArgsConstructor
public class OrderDispatchJob {
  private final ReservationStore reservations;
  private final EventPublisher publisher;

  @Scheduled(fixedDelay = 40)
  public void dispatch() throws Exception {
    for (String task : reservations.due()) {
      if (reservations.claim(task)) publisher.send("order:" + task, 0);
    }
  }
}
