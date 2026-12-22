package com.example.miaosha.order.infrastructure.persistence;

import com.example.miaosha.order.domain.OrderRepository;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderMapper extends OrderRepository {}
