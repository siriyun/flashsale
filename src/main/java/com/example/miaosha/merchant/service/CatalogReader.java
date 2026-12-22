package com.example.miaosha.merchant.service;

import com.example.miaosha.merchant.entity.Merchant;
import java.util.List;

interface CatalogReader {
  List<Merchant> list(int page, int size, int offset);

  Merchant detail(long id);

  void invalidate();
}
