package com.temp.iot.api.dto;

import jakarta.validation.constraints.NotBlank;

public class LoginReq {
  @NotBlank
  public String username;
  @NotBlank
  public String password;
}
