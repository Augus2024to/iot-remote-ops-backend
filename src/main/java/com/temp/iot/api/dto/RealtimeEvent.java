package com.temp.iot.api.dto;

import java.time.Instant;
import java.util.Map;

public class RealtimeEvent {
  public String type;
  public Instant ts;
  public Long deviceId;
  public Map<String, Object> metrics;
  public String rawJson;

  public RealtimeEvent() {}
  public RealtimeEvent(String type, Instant ts, Long deviceId, Map<String, Object> metrics, String rawJson) {
    this.type = type; this.ts = ts; this.deviceId = deviceId; this.metrics = metrics; this.rawJson = rawJson;
  }
}
