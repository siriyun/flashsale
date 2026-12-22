package com.example.miaosha.voucher.interfaces;

import com.example.miaosha.user.service.CurrentUser;
import com.example.miaosha.voucher.application.VoucherService;
import com.example.miaosha.voucher.application.VoucherView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VoucherController {
  private final CurrentUser user;
  private final VoucherService service;

  public record Redemption(String code) {}

  @PostMapping("/merchant/redemptions")
  public void redeem(@RequestBody Redemption body) {
    service.redeem(user.shop(), body.code());
  }

  @GetMapping("/me/vouchers")
  public List<VoucherView> list(@RequestParam(required = false) String status) {
    return service.list(user.id(), status);
  }

  @GetMapping("/me/vouchers/{id}")
  public VoucherView detail(@PathVariable long id) {
    return service.detail(id, user.id());
  }
}
