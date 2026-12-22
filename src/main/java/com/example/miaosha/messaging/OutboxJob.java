package com.example.miaosha.messaging;

import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.seckill.application.OrderConsumer;
import com.example.miaosha.voucher.domain.VoucherRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxJob {
  private final OutboxMapper mapper;
  private final EventPublisher publisher;
  private final Optional<OrderConsumer> reservations;
  private final OrderRepository orders;
  private final VoucherRepository vouchers;

  @Scheduled(fixedDelay = 40)
  public void dispatch() throws Exception {
    for (var event : mapper.ready(System.currentTimeMillis())) {
      if (mapper.claim(event.id(), event.attempts(), System.currentTimeMillis() + 15000) == 0)
        continue;
      long id = event.entityId();
      switch (event.kind()) {
        case "release" -> reservations.orElseThrow().restore(id);
        case "news" -> publisher.send(event.id(), 0);
        case "close" ->
            publisher.send(event.id(), orders.deadline(id) - System.currentTimeMillis());
        case "expire" ->
            publisher.send(event.id(), vouchers.expiry(id) - System.currentTimeMillis());
        default -> throw new IllegalArgumentException(event.id());
      }
      mapper.remove(event.id());
    }
  }
}
