package com.example.miaosha;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.miaosha.common.Core;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ContractTest {
  @Test
  void invalidStock() {
    for (String value : new String[] {"0", "-1", "4294967296", ""})
      assertThrows(
          IllegalArgumentException.class, () -> Core.positive(Map.of("stock", value), "stock"));
    assertEquals(100, Core.positive(Map.of("stock", "100"), "stock"));
  }

  @Test
  void requiredParametersCannotBeOmitted() {
    assertThrows(IllegalArgumentException.class, () -> Core.field(Map.of(), "phone"));
    assertThrows(IllegalArgumentException.class, () -> Core.field(Map.of("title", " "), "title"));
  }

  @Test
  void redisScriptsArePackaged() {
    assertTrue(Core.script("reserve").contains("SOLD_OUT"));
    assertTrue(Core.script("release").contains("hincrby"));
  }
}
