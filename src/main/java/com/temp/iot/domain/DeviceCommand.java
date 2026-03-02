package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

@TableName("device_command")
public class DeviceCommand extends AuditedEntity {
  @TableId(type = IdType.AUTO)
  public Long id;

  @TableField("device_id")
  public Long devicePkId;

  public String command;

  @TableField("params_json")
  public String paramsJson;

  @TableField("sent_at")
  public Instant sentAt;

  public String status; // PENDING/SENT/FAILED
}
