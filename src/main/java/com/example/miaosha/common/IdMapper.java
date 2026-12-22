package com.example.miaosha.common;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IdMapper {
  long highWaterMark();
}
