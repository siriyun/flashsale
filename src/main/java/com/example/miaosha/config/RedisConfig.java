package com.example.miaosha.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RedisConfig {
  @Bean(destroyMethod = "shutdown")
  RedissonClient redisson(@Value("${spring.data.redis.url}") String url) {
    var cfg = new Config();
    cfg.setCodec(StringCodec.INSTANCE);
    cfg.useSingleServer().setAddress(url);
    return Redisson.create(cfg);
  }
}
