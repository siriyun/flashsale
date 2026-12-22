package com.example.miaosha.seckill.domain;

public record Admission(long requestId, boolean duplicate) {
  public static Admission accepted(Purchase request) {
    return new Admission(request.id(), false);
  }

  public static Admission duplicate(long existing) {
    return new Admission(existing, true);
  }
}
