package com.temp.iot.api.dto;

import jakarta.validation.constraints.NotBlank;

public class CommandReq {
  @NotBlank
  public String command;
  // 任意 JSON 字符串（前端传）
  public String paramsJson;
}
