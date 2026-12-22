package com.example.miaosha.common;

import java.util.Locale;

public enum SaleMode {
  BASELINE,
  OPTIMIZED;

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
