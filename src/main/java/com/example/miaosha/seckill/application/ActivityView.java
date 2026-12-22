package com.example.miaosha.seckill.application;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ActivityView(
    String activityId,
    String templateId,
    String title,
    @JsonProperty("price_cents") int priceCents,
    @JsonProperty("face_cents") int faceCents,
    @JsonProperty("starts_at") long startsAt,
    @JsonProperty("ends_at") long endsAt,
    @JsonProperty("available_stock") int availableStock,
    @JsonProperty("valid_seconds") int validSeconds) {}
