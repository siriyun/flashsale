package com.example.miaosha.messaging;

public record OutboxEvent(String id, int attempts) {
  public long entityId() {
    return Long.parseLong(id.substring(id.indexOf(':') + 1));
  }

  public String kind() {
    return id.substring(0, id.indexOf(':'));
  }
}
