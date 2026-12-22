package com.example.miaosha.common.redis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.redisson.api.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisStore {
  private final RedissonClient client;

  public RBucket<String> key(String key) {
    return client.getBucket(key);
  }

  public long increment(String key) {
    return client.getAtomicLong(key).incrementAndGet();
  }

  public RScoredSortedSet<String> sortedSet(String key) {
    return client.getScoredSortedSet(key);
  }

  public String eval(String script, List<Object> keys, Object... args) {
    return client
        .getScript()
        .eval(RScript.Mode.READ_WRITE, script, RScript.ReturnType.VALUE, keys, args);
  }

  public static String script(String name) {
    try {
      return new ClassPathResource("lua/" + name + ".lua")
          .getContentAsString(StandardCharsets.UTF_8);
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
  }

  public <T> T locked(String key, Supplier<T> work) {
    var lock = client.getLock("lock:" + key);
    lock.lock();
    try {
      return work.get();
    } finally {
      lock.unlock();
    }
  }
}
