package com.temp.iot.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 本地缓存（Caffeine）：
 * - 设备鉴权/设备元信息缓存：减少 DB 压力，避免 EMQX HTTP Auth/ACL 打爆后端
 * - 设备元信息缓存：MQTT ingest 每条消息不再查库
 */
@Configuration
public class CacheConfig {

  @Bean
  public com.github.benmanes.caffeine.cache.Cache<String, Object> localCache() {
    return Caffeine.newBuilder()
        .maximumSize(200_000)
        .expireAfterAccess(Duration.ofMinutes(10))
        .recordStats()
        .build();
  }
}
