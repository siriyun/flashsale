package com.example.miaosha.seckill.application;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RequestResult(
    String status, String reason, String orderId, @JsonProperty("pay_deadline") Long payDeadline) {}
