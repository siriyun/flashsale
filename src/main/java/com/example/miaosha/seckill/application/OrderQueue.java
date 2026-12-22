package com.example.miaosha.seckill.application;

public interface OrderQueue {
  boolean hasRoom();

  void offer(long id);

  Long poll();

  boolean empty();
}
