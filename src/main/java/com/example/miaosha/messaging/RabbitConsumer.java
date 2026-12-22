package com.example.miaosha.messaging;

import com.example.miaosha.notification.service.InboxService;
import com.example.miaosha.order.application.OrderService;
import com.example.miaosha.seckill.application.OrderConsumer;
import com.example.miaosha.seckill.domain.Purchase;
import com.example.miaosha.voucher.application.VoucherService;
import com.rabbitmq.client.*;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@DependsOn("rabbitPublisher")
@DependsOnDatabaseInitialization
public class RabbitConsumer {
  private final Connection connection;
  private final Optional<OrderConsumer> ordersIn;
  private final InboxService inbox;
  private final OrderService orders;
  private final VoucherService wallet;

  @PostConstruct
  void subscribe() throws Exception {
    List<String> queues = new ArrayList<>(List.of("actions", "notifications"));
    if (ordersIn.isPresent()) queues.add("orders");
    for (String queue : queues) {
      Channel channel = connection.createChannel();
      channel.basicQos(20);
      channel.basicConsume(
          queue,
          false,
          (tag, msg) -> {
            long seq = msg.getEnvelope().getDeliveryTag();
            try {
              process(new String(msg.getBody(), StandardCharsets.UTF_8));
              channel.basicAck(seq, false);
            } catch (Exception e) {
              org.slf4j.LoggerFactory.getLogger(RabbitConsumer.class)
                  .warn("Failed delivery on {}", queue, e);
              // Retry a transient consumer failure once; exhausted deliveries remain in the failed
              // queue.
              channel.basicNack(seq, false, !msg.getEnvelope().isRedeliver());
            }
          },
          tag -> {});
    }
  }

  private void process(String msg) {
    var parts = msg.split(":");
    long id = Long.parseLong(parts[1]);
    switch (parts[0]) {
      case "order" ->
          ordersIn
              .orElseThrow()
              .consume(new Purchase(id, Long.parseLong(parts[2]), Long.parseLong(parts[3])));
      case "news" -> inbox.notifyFollowers(id);
      case "close" -> orders.close(id);
      case "expire" -> wallet.expire(id);
      default -> throw new IllegalArgumentException(msg);
    }
  }
}
