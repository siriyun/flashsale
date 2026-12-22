package com.example.miaosha.seckill.domain;

import java.util.List;

public interface RequestRepository {
  Long previous(long activity, long user);

  int claim(Purchase request);

  int removeClaim(long id);

  int register(Purchase request, long now);

  RequestState lock(long id);

  RequestState get(long id);

  List<Long> abandoned(long before);

  int success(long id);

  int releasing(long id);

  int released(long id);
}
