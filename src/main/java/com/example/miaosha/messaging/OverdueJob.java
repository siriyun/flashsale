package com.example.miaosha.messaging;

import com.example.miaosha.order.application.OrderService;
import com.example.miaosha.order.domain.OrderRepository;
import com.example.miaosha.voucher.application.VoucherService;
import com.example.miaosha.voucher.domain.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OverdueJob {
  private final OrderRepository orders;
  private final VoucherRepository vouchers;
  private final OrderService orderService;
  private final VoucherService voucherService;

  @Scheduled(fixedDelay = 2000)
  public void sweep() {
    orders.overdue(System.currentTimeMillis()).forEach(orderService::close);
    vouchers.overdue(System.currentTimeMillis()).forEach(voucherService::expire);
  }
}
