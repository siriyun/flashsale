package com.example.miaosha.seckill.application;

import com.example.miaosha.seckill.domain.Activity;
import com.example.miaosha.seckill.domain.Purchase;
import java.util.Collection;

/** Durable reservation and retry operations for asynchronous order processing. */
public interface ReservationStore {
  void initialize(Activity activity);

  String reserve(Purchase purchase);

  boolean pending(long id, long user);

  void withBuyerLock(Purchase purchase, Runnable work);

  boolean owns(Purchase purchase);

  void acknowledge(Purchase purchase);

  void release(Purchase purchase);

  Collection<String> due();

  boolean claim(String task);
}
