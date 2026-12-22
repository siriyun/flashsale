package com.example.miaosha.notification.mapper;

import com.example.miaosha.notification.vo.Message;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InboxMapper {
  Long merchant(long id);

  int follow(long user, long merchant, long now);

  int unfollow(long user, long merchant);

  List<Message> messages(long user, Boolean read, int size, int offset);

  int markRead(long id, long user, long now);

  int notifyFollowers(long templateId);
}
