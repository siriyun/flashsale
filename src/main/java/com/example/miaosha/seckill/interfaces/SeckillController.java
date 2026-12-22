package com.example.miaosha.seckill.interfaces;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.seckill.application.*;
import com.example.miaosha.user.service.CurrentUser;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SeckillController {
  private final SeckillApplicationService service;
  private final CurrentUser user;

  public record CreateActivity(String templateId, String startsAt, String endsAt, String stock) {}

  @PostMapping("/merchant/activities")
  public Map<String, String> create(@RequestBody CreateActivity body) {
    return Map.of(
        "id",
        service.create(
            user.shop(),
            Long.parseLong(field(body.templateId())),
            Long.parseLong(field(body.startsAt())),
            Long.parseLong(field(body.endsAt())),
            positive(body.stock())));
  }

  @PostMapping("/merchant/activities/{id}/publish")
  public void publish(@PathVariable long id) {
    service.publish(id, user.shop());
  }

  @GetMapping("/activities/{id}")
  public ActivityView detail(@PathVariable long id) {
    return service.detail(id);
  }

  @GetMapping("/merchants/{id}/vouchers")
  public List<ActivityView> offers(@PathVariable long id) {
    return service.offers(id);
  }

  @PostMapping("/seckill/{activity}")
  public ResponseEntity<Map<String, String>> submit(@PathVariable long activity) {
    var admission = service.submit(activity, user.id());
    String id = Long.toString(admission.requestId());
    if (admission.duplicate())
      return ResponseEntity.status(409).body(Map.of("error", "DUPLICATE", "requestId", id));
    return ResponseEntity.accepted().body(Map.of("requestId", id, "status", "PROCESSING"));
  }

  @GetMapping("/seckill/result/{id}")
  public RequestResult result(@PathVariable long id) {
    return service.result(id, user.id());
  }
}
