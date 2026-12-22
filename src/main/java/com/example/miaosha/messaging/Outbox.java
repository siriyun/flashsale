package com.example.miaosha.messaging;

import static com.example.miaosha.common.Checks.*;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class Outbox {
  private final OutboxMapper mapper;

  // Publish intent and the corresponding state transition must commit together.
  @Transactional(propagation = Propagation.MANDATORY)
  public void schedule(String kind, long id, long due) {
    mapper.add(kind + ":" + id, due);
  }
}
