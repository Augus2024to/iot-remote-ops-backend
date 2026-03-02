package com.temp.iot.service;

import com.github.benmanes.caffeine.cache.Cache;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class DeviceShadowCache {

  private final Cache<String, Object> cache;

  public DeviceShadowCache(Cache<String, Object> cache) {
    this.cache = cache;
  }

  public record Shadow(Instant ts, Map<String, Object> metrics, String lastType, String rawJson) {}

  public void put(long devicePkId, Instant ts, String type, Map<String, Object> metrics, String rawJson) {
    String key = "shadow:" + devicePkId;
    Map<String, Object> safe = metrics == null ? Collections.emptyMap() : new HashMap<>(metrics);
    cache.put(key, new Shadow(ts, safe, type, rawJson));
  }

  public Optional<Shadow> get(long devicePkId) {
    Object v = cache.getIfPresent("shadow:" + devicePkId);
    if (v instanceof Shadow s) return Optional.of(s);
    return Optional.empty();
  }
}
