package com.temp.iot.security;

import com.temp.iot.domain.RoleCode;

public class AuthPrincipal {
  public final Long userId;
  public final String username;
  public final RoleCode role;
  public final Long dealerId; // null for manufacturer

  public AuthPrincipal(Long userId, String username, RoleCode role, Long dealerId) {
    this.userId = userId;
    this.username = username;
    this.role = role;
    this.dealerId = dealerId;
  }

  public boolean isManufacturer() {
    return role == RoleCode.MANUFACTURER_ADMIN;
  }
}
