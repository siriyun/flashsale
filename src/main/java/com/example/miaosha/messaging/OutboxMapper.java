package com.example.miaosha.messaging;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OutboxMapper {
  int add(String id, long due);

  List<OutboxEvent> ready(long now);

  int claim(String id, int attempts, long retry);

  int remove(String id);
}
