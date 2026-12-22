package com.example.miaosha.seckill.domain;

public interface ActivityRepository {
  Long ownedTemplate(long template, long merchant);

  int add(Activity activity);

  Activity forPublication(long id, long merchant);

  int publishTemplate(long template, long now);

  int publish(long id, String mode);

  Activity baseline(long id);

  int deductByVersion(long id, int version);

  int deductReserved(long id);

  int restoreStock(long id);
}
