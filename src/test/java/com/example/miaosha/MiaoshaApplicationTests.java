package com.example.miaosha;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
    named = "RUN_INTEGRATION",
    matches = "true")
class MiaoshaApplicationTests {
  @Test
  void healthResponds(@LocalServerPort int port) throws Exception {
    var uri = URI.create("http://127.0.0.1:" + port + "/api/health");
    var request = HttpRequest.newBuilder(uri).GET().build();
    var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    assertEquals(200, response.statusCode(), response.body());
  }
}
