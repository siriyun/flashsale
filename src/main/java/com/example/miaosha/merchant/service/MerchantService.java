package com.example.miaosha.merchant.service;

import static com.example.miaosha.common.Checks.*;

import com.example.miaosha.common.IdGenerator;
import com.example.miaosha.merchant.dto.ProfileChange;
import com.example.miaosha.merchant.dto.TemplateRequest;
import com.example.miaosha.merchant.entity.Merchant;
import com.example.miaosha.merchant.mapper.MerchantMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MerchantService {
  private final MerchantMapper mapper;
  private final IdGenerator ids;
  private final CatalogReader catalog;

  public List<Merchant> list(int page, int size) {
    return catalog.list(page, size, offset(page, size));
  }

  public Merchant detail(long id) {
    var merchant = catalog.detail(id);
    require(merchant != null, "MERCHANT_MISSING");
    return merchant;
  }

  public void edit(long shop, ProfileChange change) {
    mapper.edit(shop, field(change.name()), field(change.address()));
    catalog.invalidate();
  }

  public String create(long shop, TemplateRequest template) {
    int face = positive(template.faceCents()), price = positive(template.priceCents());
    require(price <= face, "BAD_PRICE");
    long id = ids.next();
    mapper.createTemplate(
        id, shop, field(template.title()), face, price, positive(template.validSeconds()));
    return Long.toString(id);
  }
}
