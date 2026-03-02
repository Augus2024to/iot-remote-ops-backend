package com.temp.iot.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class DeviceCreateReq {
  @NotBlank @Size(max=64)
  public String productKey;
  @NotBlank @Size(max=64)
  public String deviceId;
  @NotBlank @Size(min=8, max=64)
  public String deviceSecret; // 明文仅用于创建；DB 内会存 hash
  @NotNull
  public Long dealerId; // 归属经销商
  @Size(max=128)
  public String alias;
}
