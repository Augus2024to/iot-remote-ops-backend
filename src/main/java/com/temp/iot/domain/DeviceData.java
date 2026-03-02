package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

@TableName("device_data")
public class DeviceData {
  @TableId(type = IdType.AUTO)
  public Long id;

  @TableField("device_id")
  public Long devicePkId;

  public Instant ts;

  public String type;

  @TableField("payload_json")
  public String payloadJson;
}
