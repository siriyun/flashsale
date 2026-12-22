package com.example.miaosha.user.mapper;

import com.example.miaosha.user.vo.Account;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper {
  int register(long id, String phone);

  long idByPhone(String phone);

  Long merchantId(long userId);

  Account account(long id);
}
