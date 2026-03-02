package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("dealer")
public class Dealer extends AuditedEntity {
  @TableId(type = IdType.AUTO)
  public Long id;

  public String code;
  public String name;
  public Boolean active;
}
