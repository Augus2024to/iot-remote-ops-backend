package com.temp.iot.api.dto;

import java.time.Instant;

public class DeviceResp {
  public Long id;
  public String productKey;
  public String deviceId;

  public Long dealerId;
  public DealerMini dealer;

  public String alias;
  public Boolean online;
  public Instant lastSeenAt;
  public Instant lastTelemetryAt;

  public Instant createdAt;
  public Instant updatedAt;

  public static class DealerMini {
    public Long id;
    public String code;
    public String name;

    public DealerMini() {}
    public DealerMini(Long id, String code, String name) {
      this.id = id; this.code = code; this.name = name;
    }
  }
}
