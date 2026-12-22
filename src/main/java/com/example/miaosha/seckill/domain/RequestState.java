package com.example.miaosha.seckill.domain;

public record RequestState(long id, long activityId, long userId, String status) {
  public boolean processing() {
    return "PROCESSING".equals(status);
  }

  public Purchase purchase() {
    return new Purchase(id, activityId, userId);
  }
}
