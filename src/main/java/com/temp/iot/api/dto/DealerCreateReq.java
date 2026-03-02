package com.temp.iot.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class DealerCreateReq {
  @NotBlank @Size(max=64)
  public String code;
  @NotBlank @Size(max=128)
  public String name;
}
