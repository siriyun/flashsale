package com.example.miaosha.notification.service;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.notification.mapper.InboxMapper;
import com.example.miaosha.notification.vo.Message;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InboxService {
  private final InboxMapper mapper;

  public void follow(long user, long merchant) {
    found(mapper.merchant(merchant));
    mapper.follow(user, merchant, System.currentTimeMillis());
  }

  public void unfollow(long user, long merchant) {
    mapper.unfollow(user, merchant);
  }

  public List<Message> messages(long user, Boolean read, int page, int size) {
    return mapper.messages(user, read, size, offset(page, size));
  }

  public void markRead(long user, long id) {
    mapper.markRead(id, user, System.currentTimeMillis());
  }

  public void notifyFollowers(long templateId) {
    mapper.notifyFollowers(templateId);
  }
}
