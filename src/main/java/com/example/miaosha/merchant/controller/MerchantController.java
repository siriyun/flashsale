package com.example.miaosha.merchant.controller;

import com.example.miaosha.merchant.dto.ProfileChange;
import com.example.miaosha.merchant.dto.TemplateRequest;
import com.example.miaosha.merchant.entity.Merchant;
import com.example.miaosha.merchant.service.MerchantService;
import com.example.miaosha.user.service.CurrentUser;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MerchantController {
  private final CurrentUser user;
  private final MerchantService service;

  @GetMapping("/merchants")
  public List<Merchant> list(
      @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
    return service.list(page, size);
  }

  @GetMapping("/merchants/{id}")
  public Merchant detail(@PathVariable long id) {
    return service.detail(id);
  }

  @PatchMapping("/merchant/profile")
  public void edit(@RequestBody ProfileChange body) {
    service.edit(user.shop(), body);
  }

  @PostMapping("/merchant/vouchers")
  public Map<String, String> create(@RequestBody TemplateRequest body) {
    return Map.of("id", service.create(user.shop(), body));
  }
}
