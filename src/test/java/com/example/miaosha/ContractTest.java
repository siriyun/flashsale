package com.example.miaosha;

import static org.junit.jupiter.api.Assertions.*;

import com.example.miaosha.common.Checks;
import com.example.miaosha.common.redis.RedisStore;
import org.junit.jupiter.api.Test;

class ContractTest {
  @Test
  void invalidStock() {
    for (String value : new String[] {"0", "-1", "4294967296", ""})
      assertThrows(IllegalArgumentException.class, () -> Checks.positive(value));
    assertEquals(100, Checks.positive("100"));
  }

  @Test
  void requiredParametersCannotBeOmitted() {
    assertThrows(IllegalArgumentException.class, () -> Checks.field(null));
    assertThrows(IllegalArgumentException.class, () -> Checks.field(" "));
  }

  @Test
  void redisScriptsArePackaged() {
    assertTrue(RedisStore.script("reserve").contains("SOLD_OUT"));
    assertTrue(RedisStore.script("release").contains("hincrby"));
  }
}
