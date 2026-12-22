package com.example.miaosha.seckill.application.job;

import com.example.miaosha.seckill.application.OrderPlacement;
import com.example.miaosha.seckill.application.OrderQueue;
import com.example.miaosha.seckill.domain.RequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("baseline")
@RequiredArgsConstructor
public class LocalOrderJob {
  private final OrderQueue queue;
  private final RequestRepository requests;
  private final OrderPlacement placement;

  @Scheduled(fixedDelay = 20)
  public void drain() {
    for (int i = 0; i < 100; i++) {
      Long id = queue.poll();
      if (id == null) return;
      placement.fromQueue(id);
    }
  }

  @Scheduled(fixedDelay = 3000)
  public void recover() {
    if (queue.empty()) requests.abandoned(System.currentTimeMillis() - 3000).forEach(queue::offer);
  }
}
