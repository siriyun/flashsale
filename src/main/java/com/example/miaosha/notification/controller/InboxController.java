package com.example.miaosha.notification.controller;

import com.example.miaosha.notification.service.InboxService;
import com.example.miaosha.notification.vo.Message;
import com.example.miaosha.user.service.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class InboxController {
  private final InboxService inbox;
  private final CurrentUser user;

  @PutMapping("/follows/{id}")
  public void follow(@PathVariable long id) {
    inbox.follow(user.id(), id);
  }

  @DeleteMapping("/follows/{id}")
  public void unfollow(@PathVariable long id) {
    inbox.unfollow(user.id(), id);
  }

  @GetMapping("/messages")
  public List<Message> messages(
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) Boolean read) {
    return inbox.messages(user.id(), read, page, size);
  }

  @PatchMapping("/messages/{id}/read")
  public void read(@PathVariable long id) {
    inbox.markRead(user.id(), id);
  }
}
