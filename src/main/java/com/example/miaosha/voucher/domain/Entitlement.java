package com.example.miaosha.voucher.domain;

public record Entitlement(long userId, long merchantId, int validSeconds) {}
