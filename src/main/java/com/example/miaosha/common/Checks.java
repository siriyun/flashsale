package com.example.miaosha.common;

public final class Checks {
  private Checks() {}

  public static String field(String value) {
    if (value == null || value.isBlank() || value.length() > 100)
      throw new IllegalArgumentException();
    return value;
  }

  public static int positive(String value) {
    int n = Integer.parseInt(field(value));
    if (n <= 0) throw new IllegalArgumentException();
    return n;
  }

  public static int offset(int page, int size) {
    require(page > 0 && page < 100000 && size > 0 && size <= 100, "BAD_PAGE");
    return (page - 1) * size;
  }

  public static <T> T found(T value) {
    if (value == null) throw new BusinessException("NOT_FOUND");
    return value;
  }

  public static void require(boolean ok, String error) {
    if (!ok) throw new BusinessException(error);
  }
}
