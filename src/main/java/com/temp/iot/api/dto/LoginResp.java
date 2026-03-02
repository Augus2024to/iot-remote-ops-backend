package com.temp.iot.api.dto;

public class LoginResp {
  public String token;
  public String role;
  public Long dealerId;

  public LoginResp(String token, String role, Long dealerId) {
    this.token = token;
    this.role = role;
    this.dealerId = dealerId;
  }
}
