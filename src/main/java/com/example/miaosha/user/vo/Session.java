package com.example.miaosha.user.vo;

public record Session(String token, int expiresIn, Account account) {}
