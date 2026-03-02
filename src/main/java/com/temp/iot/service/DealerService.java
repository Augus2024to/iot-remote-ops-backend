package com.temp.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.temp.iot.domain.Dealer;
import com.temp.iot.mapper.DealerMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DealerService {
  private final DealerMapper mapper;

  public DealerService(DealerMapper mapper) {
    this.mapper = mapper;
  }

  public List<Dealer> list() {
    return mapper.selectList(new QueryWrapper<Dealer>().orderByDesc("id"));
  }

  @Transactional
  public Dealer create(String code, String name) {
    Long cnt = mapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Dealer>().eq("code", code));
    if (cnt != null && cnt > 0) throw new IllegalArgumentException("dealer code already exists");

    var d = new Dealer();
    d.code = code;
    d.name = name;
    d.active = true;
    mapper.insert(d);
    return d;
  }
}
