package com.example.miaosha.merchant.mapper;

import com.example.miaosha.merchant.entity.Merchant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MerchantMapper {
  List<Merchant> list(int size, int offset);

  Merchant detail(long id);

  int edit(long id, String name, String address);

  int createTemplate(long id, long merchant, String title, int face, int price, int duration);
}
