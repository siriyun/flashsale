package com.example.miaosha.seckill.infrastructure.redis;

import com.example.miaosha.common.redis.RedisStore;
import com.example.miaosha.seckill.application.ReservationStore;
import com.example.miaosha.seckill.domain.*;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("optimized")
@RequiredArgsConstructor
public class RedisReservations implements ReservationStore {
  private final RedisStore redis;
  private static final String RESERVE = RedisStore.script("reserve");
  private static final String RELEASE = RedisStore.script("release");
  private static final String INITIALIZE = RedisStore.script("initialize-sale");
  private static final String LEASE = RedisStore.script("claim-dispatch");
  private static final String DISPATCH = "dispatch";

  public void initialize(Activity a) {
    redis.eval(
        INITIALIZE,
        List.of("sale:" + a.id()),
        "" + a.totalStock(),
        "" + a.startsAt(),
        "" + a.endsAt());
  }

  private String task(Purchase p) {
    return p.id() + ":" + p.activityId() + ":" + p.userId();
  }

  public String reserve(Purchase p) {
    return redis.eval(
        RESERVE,
        List.of("sale:" + p.activityId(), "pending:" + p.id(), DISPATCH),
        "" + System.currentTimeMillis(),
        "" + p.userId(),
        "" + p.id(),
        task(p));
  }

  public boolean pending(long id, long user) {
    return Long.toString(user).equals(redis.key("pending:" + id).get());
  }

  public void withBuyerLock(Purchase p, Runnable work) {
    redis.locked(
        "order:" + p.activityId() + ":" + p.userId(),
        () -> {
          work.run();
          return null;
        });
  }

  public boolean owns(Purchase p) {
    return Long.toString(p.id())
        .equals(
            redis.eval(
                "return redis.call('hget',KEYS[1],ARGV[1])",
                List.of("sale:" + p.activityId()),
                "" + p.userId()));
  }

  public void acknowledge(Purchase p) {
    redis.key("pending:" + p.id()).delete();
    redis.sortedSet(DISPATCH).remove(task(p));
  }

  public void release(Purchase p) {
    redis.eval(RELEASE, List.of("sale:" + p.activityId()), "" + p.userId(), "" + p.id());
  }

  public Collection<String> due() {
    return redis.sortedSet(DISPATCH).valueRange(0, true, System.currentTimeMillis(), true, 0, 100);
  }

  public boolean claim(String task) {
    long now = System.currentTimeMillis();
    return redis.eval(LEASE, List.of(DISPATCH), task, "" + now, "" + (now + 15000)) != null;
  }
}
