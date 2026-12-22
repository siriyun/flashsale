package com.example.miaosha.order.interfaces;

import com.example.miaosha.order.application.*;
import com.example.miaosha.user.service.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrderController {
  private final CurrentUser user;
  private final OrderService service;

  @GetMapping("/me/orders/{id}")
  public OrderView detail(@PathVariable long id) {
    return service.detail(id, user.id());
  }

  @GetMapping("/me/orders")
  public List<OrderView> mine(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long activityId,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size) {
    return service.list(false, user.id(), status, activityId, page, size);
  }

  @GetMapping("/merchant/orders")
  public List<OrderView> merchant(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long activityId,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size) {
    return service.list(true, user.shop(), status, activityId, page, size);
  }

  @GetMapping("/merchant/activities/{id}/sales")
  public Sales sales(@PathVariable long id) {
    return service.sales(id, user.shop());
  }
}
