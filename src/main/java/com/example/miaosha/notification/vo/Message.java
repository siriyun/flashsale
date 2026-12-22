package com.example.miaosha.notification.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Message(
    long id,
    @JsonProperty("user_id") long userId,
    @JsonProperty("event_id") long eventId,
    @JsonProperty("merchant_id") long merchantId,
    String title,
    @JsonProperty("read_at") Long readAt) {}
