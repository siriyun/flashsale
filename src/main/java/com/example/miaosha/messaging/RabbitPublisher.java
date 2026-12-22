package com.example.miaosha.messaging;

import com.rabbitmq.client.*;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RabbitPublisher implements EventPublisher {
  private final Connection connection;
  private Channel publisher;
  private final AtomicBoolean returned = new AtomicBoolean();

  @PostConstruct
  private void openPublisher() throws Exception {
    publisher = connection.createChannel();
    publisher.exchangeDeclare("new-voucher", "fanout", true);
    for (String q : List.of("orders", "actions", "notifications", "failed")) {
      publisher.queueDeclare(
          q,
          true,
          false,
          false,
          q.equals("failed")
              ? Map.of()
              : Map.of("x-dead-letter-exchange", "", "x-dead-letter-routing-key", "failed"));
    }
    publisher.queueBind("notifications", "new-voucher", "");
    publisher.queueDeclare(
        "timer",
        true,
        false,
        false,
        Map.of("x-dead-letter-exchange", "", "x-dead-letter-routing-key", "actions"));
    publisher.confirmSelect();
    publisher.addReturnListener(r -> returned.set(true));
  }

  public synchronized void send(String msg, long delay) throws Exception {
    if (!publisher.isOpen()) openPublisher();
    var props = new AMQP.BasicProperties.Builder().deliveryMode(2);
    if (delay > 0) props.expiration("" + delay);
    boolean news = msg.startsWith("news:");
    String routing =
        news ? "" : msg.startsWith("order:") ? "orders" : delay > 0 ? "timer" : "actions";
    returned.set(false);
    publisher.basicPublish(
        news ? "new-voucher" : "",
        routing,
        true,
        props.build(),
        msg.getBytes(StandardCharsets.UTF_8));
    if (!publisher.waitForConfirms(3000) || returned.get())
      throw new IllegalStateException("Publish not confirmed");
  }
}
