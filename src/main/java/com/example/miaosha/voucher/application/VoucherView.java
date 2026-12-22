package com.example.miaosha.voucher.application;

import com.fasterxml.jackson.annotation.JsonProperty;

public record VoucherView(
    String id, String status, @JsonProperty("expires_at") long expiresAt, String code) {}
