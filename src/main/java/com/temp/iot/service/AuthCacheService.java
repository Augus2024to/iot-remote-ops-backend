package com.temp.iot.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.temp.iot.domain.AppUser;
import com.temp.iot.domain.Device;
import com.temp.iot.mapper.DeviceMapper;
import com.temp.iot.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * EMQX HTTP Auth/ACL 本地缓存：
 * - 减少每次 connect/publish/subscribe 的 DB 查询
 * - 缓存命中时只做 bcrypt 校验（CPU 可控）
 */
@Service
public class AuthCacheService {

  private final Cache<String, Object> cache;
  private final UserMapper userMapper;
  private final DeviceMapper deviceMapper;
  private final PasswordEncoder encoder;

  public AuthCacheService(Cache<String, Object> cache, UserMapper userMapper, DeviceMapper deviceMapper, PasswordEncoder encoder) {
    this.cache = cache;
    this.userMapper = userMapper;
    this.deviceMapper = deviceMapper;
    this.encoder = encoder;
  }

  public record UserAuth(String username, String passwordHash, Boolean active) {}
  public record DeviceAuth(String productKey, String deviceId, String secretHash) {}

  public Optional<UserAuth> getUser(String username) {
    if (username == null) username = "";
    String key = "u:" + username;
    Object v = cache.getIfPresent(key);
    if (v instanceof UserAuth ua) return Optional.of(ua);
    if (v == NullValue.INSTANCE) return Optional.empty();

    AppUser user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AppUser>()
        .eq("username", username));
    if (user == null) {
      cache.put(key, NullValue.INSTANCE);
      return Optional.empty();
    }
    UserAuth ua = new UserAuth(user.username, user.passwordHash, user.active);
    cache.put(key, ua);
    return Optional.of(ua);
  }

  public Optional<DeviceAuth> getDevice(String productKey, String deviceId) {
    if (productKey == null) productKey = "";
    if (deviceId == null) deviceId = "";
    String key = "d:" + productKey + ":" + deviceId;
    Object v = cache.getIfPresent(key);
    if (v instanceof DeviceAuth da) return Optional.of(da);
    if (v == NullValue.INSTANCE) return Optional.empty();

    Device dev = deviceMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Device>()
        .eq("product_key", productKey)
        .eq("device_id", deviceId));
    if (dev == null) {
      cache.put(key, NullValue.INSTANCE);
      return Optional.empty();
    }
    DeviceAuth da = new DeviceAuth(dev.productKey, dev.deviceId, dev.secretHash);
    cache.put(key, da);
    return Optional.of(da);
  }

  public boolean verifyUserPassword(UserAuth ua, String raw) {
    if (ua == null || ua.passwordHash() == null) return false;
    if (ua.active() != null && !ua.active()) return false;
    return encoder.matches(raw == null ? "" : raw, ua.passwordHash());
  }

  public boolean verifyDevicePassword(DeviceAuth da, String raw) {
    if (da == null || da.secretHash() == null) return false;
    return encoder.matches(raw == null ? "" : raw, da.secretHash());
  }

  /** 简单的 negative cache 标记 */
  enum NullValue { INSTANCE }
}
