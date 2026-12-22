package com.example.miaosha.config;

import static com.example.miaosha.common.Core.*;

import com.example.miaosha.common.Core;
import com.example.miaosha.notification.Inbox;
import com.example.miaosha.order.Orders;
import com.example.miaosha.seckill.FlashSale;
import com.example.miaosha.voucher.Wallet;
import com.rabbitmq.client.*;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;

@Component
@RequiredArgsConstructor
public class Events {
  private final Core c;
  private final JdbcTemplate db;
  private final FlashSale flash;
  private final Orders orders;
  private final Wallet wallet;
  private final Inbox inbox;
  @Value("${spring.rabbitmq.host}") private String host;
  @Value("${spring.rabbitmq.port}") private int port;
  @Value("${spring.rabbitmq.username}") private String username;
  @Value("${spring.rabbitmq.password}") private String password;
  private Connection connection;
  private Channel publisher;
  private final AtomicBoolean returned = new AtomicBoolean();

  @PostConstruct
  void connect() throws Exception {
    var f = new ConnectionFactory();
    f.setHost(host);
    f.setPort(port);
    f.setUsername(username);
    f.setPassword(password);
    connection = f.newConnection();
    openPublisher();
    for (String queue : List.of("orders", "actions", "notifications")) {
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
              org.slf4j.LoggerFactory.getLogger(Events.class)
                  .warn("Failed delivery on {}", queue, e);
              // Retry a transient consumer failure once; exhausted deliveries remain in the failed
              // queue.
              channel.basicNack(seq, false, !msg.getEnvelope().isRedeliver());
            }
          },
          tag -> {});
    }
  }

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

  @PreDestroy
  void shutdown() throws Exception {
    if (connection != null) connection.close();
  }

  private void process(String msg) {
    var parts = msg.split(":");
    long id = Long.parseLong(parts[1]);
    switch (parts[0]) {
      case "order" -> flash.consume(id, Long.parseLong(parts[2]), Long.parseLong(parts[3]));
      case "news" -> inbox.notifyFollowers(id);
      case "close" -> orders.close(id);
      case "expire" -> wallet.expire(id);
      default -> throw new IllegalArgumentException(msg);
    }
  }

  private void send(String msg, long delay) throws Exception {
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

  @Scheduled(fixedDelay = 40)
  public void dispatch() throws Exception {
    if (!c.base) {
      var set = c.redis.<String>getScoredSortedSet("dispatch");
      for (String item : set.valueRange(0, true, now(), true, 0, 100)) {
        String acquired =
            c.lua(
                "local v=redis.call('zscore',KEYS[1],ARGV[1]); if v and"
                    + " tonumber(v)<=tonumber(ARGV[2]) then"
                    + " redis.call('zadd',KEYS[1],ARGV[3],ARGV[1]);return 'yes' end",
                List.of("dispatch"),
                item,
                "" + now(),
                "" + (now() + 15000));
        if (acquired != null) send("order:" + item, 0);
      }
    }
    for (var r :
        db.queryForList(
            "select * from outbox_event where due_at<=? or attempts=0 order by due_at limit 100",
            now())) {
      String event = (String) r.get("id");
      if (db.update(
              "update outbox_event set attempts=attempts+1,due_at=? where id=? and attempts=?",
              now() + 15000,
              event,
              r.get("attempts"))
          == 0) continue;
      if (event.startsWith("release:")) flash.restore(Long.parseLong(event.substring(8)));
      else if (event.startsWith("news:")) send(event, 0);
      else {
        long id = Long.parseLong(event.split(":")[1]);
        long due =
            db.queryForObject(
                event.startsWith("close:")
                    ? "select pay_deadline from voucher_order where id=?"
                    : "select expires_at from user_voucher where id=?",
                Long.class,
                id);
        send(event, due - now());
      }
      db.update("delete from outbox_event where id=?", event);
    }
  }

  @Scheduled(fixedDelay = 2000)
  public void overdue() {
    db.queryForList(
            "select id from voucher_order where status='PENDING' and pay_deadline<=? limit 200",
            Long.class,
            now())
        .forEach(orders::close);
    db.queryForList(
            "select id from user_voucher where status='AVAILABLE' and expires_at<=? limit 200",
            Long.class,
            now())
        .forEach(wallet::expire);
  }
}
