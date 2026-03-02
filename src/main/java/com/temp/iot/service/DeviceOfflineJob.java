package com.temp.iot.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class DeviceOfflineJob {

  private final JdbcTemplate jdbc;

  @Value("${app.offline.threshold-seconds:180}")
  private long thresholdSeconds;

  public DeviceOfflineJob(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Scheduled(fixedDelayString = "${app.offline.check-interval-ms:60000}")
  public void markOffline() {
    Instant cutoff = Instant.now().minus(thresholdSeconds, ChronoUnit.SECONDS);
    jdbc.update("UPDATE device SET online=0 WHERE online=1 AND last_seen_at IS NOT NULL AND last_seen_at < ?", cutoff);
  }
}
