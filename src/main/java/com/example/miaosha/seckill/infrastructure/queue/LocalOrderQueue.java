package com.example.miaosha.seckill.infrastructure.queue;

import com.example.miaosha.seckill.application.OrderQueue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("baseline")
public class LocalOrderQueue implements OrderQueue {
  private final BlockingQueue<Long> queue = new ArrayBlockingQueue<>(4096);

  public boolean hasRoom() {
    return queue.remainingCapacity() > 0;
  }

  public void offer(long id) {
    queue.offer(id);
  }

  public Long poll() {
    return queue.poll();
  }

  public boolean empty() {
    return queue.isEmpty();
  }
}
