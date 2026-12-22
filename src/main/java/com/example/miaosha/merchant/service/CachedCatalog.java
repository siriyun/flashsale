package com.example.miaosha.merchant.service;

import com.example.miaosha.common.redis.RedisStore;
import com.example.miaosha.merchant.entity.Merchant;
import com.example.miaosha.merchant.mapper.MerchantMapper;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("optimized")
@RequiredArgsConstructor
class CachedCatalog implements CatalogReader {
  private final MerchantMapper mapper;
  private final RedisStore redis;
  private final ObjectMapper json;
  private final ExecutorService pool = Executors.newFixedThreadPool(3);
  private static final String VERSION = "catalog-version";
  private static final String REBUILD = RedisStore.script("refresh-catalog");

  public List<Merchant> list(int page, int size, int offset) {
    return cached(
        page + "-" + size, () -> mapper.list(size, offset), new TypeReference<List<Merchant>>() {});
  }

  public Merchant detail(long id) {
    return cached(Long.toString(id), () -> mapper.detail(id), new TypeReference<Merchant>() {});
  }

  public void invalidate() {
    redis.increment(VERSION);
  }

  private <T> T cached(String name, Supplier<T> load, TypeReference<T> type) {
    var counter = redis.key(VERSION);
    String version = counter.get();
    if (version == null) {
      counter.setIfAbsent("1");
      version = counter.get();
    }
    String key = "catalog:" + version + ":" + name;
    String hit = redis.key(key).get();
    if (hit == null)
      hit =
          redis.locked(
              key,
              () -> {
                String existing = redis.key(key).get();
                if (existing != null) return existing;
                String value = encode(load);
                long ttl =
                    value.endsWith("|null") ? 30 : 300 + ThreadLocalRandom.current().nextInt(120);
                redis.key(key).set(value, Duration.ofSeconds(ttl));
                return value;
              });
    int pos = hit.indexOf('|');
    if (Long.parseLong(hit.substring(0, pos)) < System.currentTimeMillis())
      refresh(key, version, load);
    return json.readValue(hit.substring(pos + 1), type);
  }

  private void refresh(String key, String version, Supplier<?> load) {
    String ticket = UUID.randomUUID().toString(), lock = key + ":rebuild";
    if (redis.key(lock).setIfAbsent(ticket, Duration.ofSeconds(15))) {
      pool.submit(
          () -> redis.eval(REBUILD, List.of(lock, VERSION, key), ticket, version, encode(load)));
    }
  }

  private String encode(Supplier<?> loader) {
    return (System.currentTimeMillis() + 60000) + "|" + json.writeValueAsString(loader.get());
  }

  @PreDestroy
  void shutdown() {
    pool.shutdown();
  }
}
