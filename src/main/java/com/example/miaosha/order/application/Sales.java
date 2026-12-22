package com.example.miaosha.order.application;

public record Sales(long orders, long paid, long redeemed, long refunded, long netCents) {}
