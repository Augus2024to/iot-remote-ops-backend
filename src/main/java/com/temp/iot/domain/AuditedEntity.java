package com.temp.iot.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import java.time.Instant;

/**
 * 审计字段：由 MySQL 默认值/ON UPDATE 自动维护
 */
public class AuditedEntity {
  @TableField("created_at")
  public Instant createdAt;

  @TableField("updated_at")
  public Instant updatedAt;
}
