package com.example.miaosha.payment.infrastructure.persistence;

import com.example.miaosha.payment.domain.PaymentLedger;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentMapper extends PaymentLedger {}
