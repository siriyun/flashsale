package com.example.miaosha.order.application;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OrderView(
    String id,
    String activityId,
    String status,
    @JsonProperty("price_cents") int priceCents,
    @JsonProperty("pay_deadline") long payDeadline,
    @JsonProperty("created_at") long createdAt) {}
