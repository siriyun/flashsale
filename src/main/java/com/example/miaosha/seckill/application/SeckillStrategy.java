package com.example.miaosha.seckill.application;

import com.example.miaosha.seckill.domain.Activity;
import com.example.miaosha.seckill.domain.Admission;
import com.example.miaosha.seckill.domain.Purchase;

/** One admission strategy is selected at startup for the entire deployment. */
public interface SeckillStrategy {
  Admission submit(Purchase request);

  void publish(Activity activity);

  boolean pending(long id, long user);

  void cancel(long requestId);
}
