package com.example.miaosha.voucher.application;

import java.util.List;

public interface VoucherQueries {
  List<VoucherView> list(long user, String status);

  VoucherView detail(long id, long user, long now);
}
