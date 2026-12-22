package com.example.miaosha.payment.interfaces;

import com.example.miaosha.payment.application.PaymentService;
import com.example.miaosha.user.service.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/orders")
@RequiredArgsConstructor
public class PaymentController {
  private final CurrentUser user;
  private final PaymentService service;

  public record MockPayment(String success) {}

  public record Receipt(String voucherId) {}

  @PostMapping("/{id}/mock-pay")
  public Receipt pay(@PathVariable long id, @RequestBody MockPayment payment) {
    return new Receipt(Long.toString(service.pay(id, user.id(), payment.success())));
  }
}
