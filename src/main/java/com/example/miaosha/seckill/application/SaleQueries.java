package com.example.miaosha.seckill.application;

import java.util.List;

public interface SaleQueries {
  ActivityView detail(long id, String mode);

  List<ActivityView> offers(long merchant, String mode);

  RequestResult result(long id, long user);
}
