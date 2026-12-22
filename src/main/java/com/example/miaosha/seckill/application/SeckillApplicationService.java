package com.example.miaosha.seckill.application;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.IdGenerator;
import com.example.miaosha.common.SaleMode;
import com.example.miaosha.messaging.Outbox;
import com.example.miaosha.seckill.domain.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SeckillApplicationService {
  private final ActivityRepository activities;
  private final SaleQueries queries;
  private final SaleMode mode;
  private final IdGenerator ids;
  private final Outbox outbox;
  private final SeckillStrategy strategy;

  public String create(long shop, long template, long start, long end, int stock) {
    Activity activity =
        Activity.draft(ids.next(), template, start, end, stock, System.currentTimeMillis());
    found(activities.ownedTemplate(template, shop));
    activities.add(activity);
    return Long.toString(activity.id());
  }

  @Transactional
  public void publish(long id, long shop) {
    Activity activity = found(activities.forPublication(id, shop));
    if (activity.published()) return;
    long now = System.currentTimeMillis();
    if (activities.publishTemplate(activity.templateId(), now) > 0)
      outbox.schedule("news", activity.templateId(), now);
    strategy.publish(activity);
    activities.publish(id, mode.label());
  }

  public Admission submit(long activity, long user) {
    return strategy.submit(new Purchase(ids.next(), activity, user));
  }

  public RequestResult result(long id, long user) {
    if (strategy.pending(id, user)) return new RequestResult("PROCESSING", null, null, null);
    return found(queries.result(id, user));
  }

  public ActivityView detail(long id) {
    return found(queries.detail(id, mode.label()));
  }

  public List<ActivityView> offers(long shop) {
    return queries.offers(shop, mode.label());
  }
}
