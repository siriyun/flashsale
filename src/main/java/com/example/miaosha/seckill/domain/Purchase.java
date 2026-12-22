package com.example.miaosha.seckill.domain;

/** The request ID is also the idempotency key and future order ID. */
public record Purchase(long id, long activityId, long userId) {}
