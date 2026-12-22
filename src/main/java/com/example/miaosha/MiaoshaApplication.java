package com.example.miaosha;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class MiaoshaApplication {

  public static void main(String[] args) {
    SpringApplication.run(MiaoshaApplication.class, args);
  }
}
