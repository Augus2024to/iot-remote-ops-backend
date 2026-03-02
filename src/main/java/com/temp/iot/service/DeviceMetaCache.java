package com.temp.iot.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.temp.iot.domain.Device;
import com.temp.iot.mapper.DeviceMapper;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * MQTT ingest 使用的设备元信息缓存：
 * - 每条 up 消息都查一次 device 表会造成极高 DB 压力
 * - 这里缓存 productKey+deviceId -> (id, dealerId)
 */
@Service
public class DeviceMetaCache {

  private final Cache<String, Object> cache;
  private final DeviceMapper deviceMapper;

  public DeviceMetaCache(Cache<String, Object> cache, DeviceMapper deviceMapper) {
    this.cache = cache;
    this.deviceMapper = deviceMapper;
  }

  public record DeviceMeta(long id, long dealerId) {}

  public Optional<DeviceMeta> get(String productKey, String deviceId) {
    String key = "m:" + productKey + ":" + deviceId;
    Object v = cache.getIfPresent(key);
    if (v instanceof DeviceMeta dm) return Optional.of(dm);
    if (v == NullValue.INSTANCE) return Optional.empty();

    Device dev = deviceMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Device>()
        .select("id", "dealer_id")
        .eq("product_key", productKey)
        .eq("device_id", deviceId));
    if (dev == null) {
      cache.put(key, NullValue.INSTANCE);
      return Optional.empty();
    }
    DeviceMeta dm = new DeviceMeta(dev.id, dev.dealerId);
    cache.put(key, dm);
    return Optional.of(dm);
  }

  enum NullValue { INSTANCE }
}
