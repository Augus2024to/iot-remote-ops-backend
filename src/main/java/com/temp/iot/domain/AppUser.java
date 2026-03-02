package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("app_user")
public class AppUser extends AuditedEntity {
  @TableId(type = IdType.AUTO)
  public Long id;

  public String username;

  @TableField("password_hash")
  public String passwordHash;

  // 存库为 VARCHAR，使用 EnumTypeHandler 映射为 name()
  public RoleCode role;

  @TableField("dealer_id")
  public Long dealerId;

  public Boolean active;

  @TableField(exist = false)
  public Dealer dealer;
}
