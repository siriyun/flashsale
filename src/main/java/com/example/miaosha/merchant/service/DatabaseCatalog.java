package com.example.miaosha.merchant.service;

import com.example.miaosha.merchant.entity.Merchant;
import com.example.miaosha.merchant.mapper.MerchantMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("baseline")
@RequiredArgsConstructor
class DatabaseCatalog implements CatalogReader {
  private final MerchantMapper mapper;

  public List<Merchant> list(int page, int size, int offset) {
    return mapper.list(size, offset);
  }

  public Merchant detail(long id) {
    return mapper.detail(id);
  }

  public void invalidate() {
    /* Reads always go directly to MySQL. */
  }
}
