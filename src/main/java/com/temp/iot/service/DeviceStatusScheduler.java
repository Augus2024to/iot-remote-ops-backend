package com.temp.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.temp.iot.domain.Device;
import com.temp.iot.mapper.DeviceMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class DeviceStatusScheduler {

  private final DeviceMapper deviceMapper;

  @Value("${app.device.offline-threshold-seconds:130}")
  private long offlineThresholdSeconds;

  public DeviceStatusScheduler(DeviceMapper deviceMapper) {
    this.deviceMapper = deviceMapper;
  }

  // 每 30 秒扫描在线设备，超过阈值则标记离线（用于 60s 心跳）
  @Scheduled(fixedDelay = 30000)
  public void markOffline() {
    var qw = new QueryWrapper<Device>()
        .eq("online", true)
        .orderByAsc("last_seen_at")
        .last("LIMIT 200");

    var list = deviceMapper.selectList(qw);
    if (list == null || list.isEmpty()) return;

    var now = Instant.now();
    for (var d : list) {
      boolean shouldOffline = false;

      if (d.lastSeenAt == null) {
        shouldOffline = true;
      } else {
        var age = now.getEpochSecond() - d.lastSeenAt.getEpochSecond();
        if (age > offlineThresholdSeconds) shouldOffline = true;
        else break; // lastSeen 升序，遇到未超时可提前结束
      }

      if (shouldOffline) {
        deviceMapper.update(null, new UpdateWrapper<Device>()
            .eq("id", d.id)
            .set("online", false));
      }
    }
  }
}
