package com.example.miaosha.config;

import com.example.miaosha.common.SaleMode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class SaleConfig {
  @Bean
  @Profile("baseline")
  SaleMode baselineMode() {
    return SaleMode.BASELINE;
  }

  @Bean
  @Profile("optimized")
  SaleMode optimizedMode() {
    return SaleMode.OPTIMIZED;
  }
}
