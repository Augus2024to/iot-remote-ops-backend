package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

@TableName("device")
public class Device extends AuditedEntity {
  @TableId(type = IdType.AUTO)
  public Long id;

  @TableField("product_key")
  public String productKey;

  @TableField("device_id")
  public String deviceId;

  // bcrypt hash（不要明文保存/不要对外返回）
  @TableField("secret_hash")
  public String secretHash;

  @TableField("dealer_id")
  public Long dealerId;

  public String alias;

  public Boolean online;

  @TableField("last_seen_at")
  public Instant lastSeenAt;

  @TableField("last_telemetry_at")
  public Instant lastTelemetryAt;

  @TableField(exist = false)
  public Dealer dealer;
}
