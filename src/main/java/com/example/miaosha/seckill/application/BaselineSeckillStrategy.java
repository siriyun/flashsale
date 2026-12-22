package com.example.miaosha.seckill.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.seckill.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("baseline")
@RequiredArgsConstructor
public class BaselineSeckillStrategy implements SeckillStrategy {
  private final ActivityRepository activities;
  private final RequestRepository requests;
  private final OrderQueue queue;
  private final TransactionTemplate tx;

  // Keep serialization through commit and enqueue. Only one baseline JVM is supported.
  @Override
  public synchronized Admission submit(Purchase request) {
    Admission result = tx.execute(status -> reserve(request));
    if (!result.duplicate()) queue.offer(request.id());
    return result;
  }

  private Admission reserve(Purchase request) {
    var activity = found(activities.baseline(request.activityId()));
    activity.checkWindow(System.currentTimeMillis());
    Long previous = requests.previous(activity.id(), request.userId());
    if (previous != null) return Admission.duplicate(previous);
    require(queue.hasRoom(), "BUSY");
    require(activities.deductByVersion(activity.id(), activity.version()) == 1, "SOLD_OUT");
    require(
        requests.claim(request) == 1 && requests.register(request, System.currentTimeMillis()) == 1,
        "BUSY");
    return Admission.accepted(request);
  }

  // MySQL already holds the reservation and processing status in this mode.
  @Override
  public boolean pending(long id, long user) {
    return false;
  }

  @Override
  public void publish(Activity activity) {}

  @Override
  public void cancel(long requestId) {}
}
