package com.example.miaosha.messaging;

public interface EventPublisher {
  void send(String message, long delayMillis) throws Exception;
}
