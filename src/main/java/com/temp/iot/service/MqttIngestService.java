package com.temp.iot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.temp.iot.service.DeviceRealtimeHub;
import com.temp.iot.service.DeviceShadowCache;

import jakarta.annotation.PreDestroy;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT 上报接入（Netty-based client）：
 * - 使用 HiveMQ MQTT Client（Netty）非阻塞订阅
 * - 使用本地缓存避免每条消息查 device 表
 * - device_data 批量写入（batch insert）
 * - last_seen/online 更新节流（心跳不必每条都 update）
 */
@Service
public class MqttIngestService {

  private final DeviceRealtimeHub hub;
  private final DeviceShadowCache shadow;
  private final com.temp.iot.mapper.DeviceCommandMapper cmdMapper;


  @Value("${app.mqtt.enabled:true}")
  private boolean enabled;

  @Value("${app.mqtt.fail-fast:false}")
  private boolean failFast;

  /** 重试间隔（秒） */
  @Value("${app.mqtt.retry-seconds:10}")
  private long retrySeconds;

  /** 订阅主题（默认 v1/+/+/up） */
  @Value("${app.mqtt.subscribe-topic-filter:v1/+/+/up}")
  private String topicFilter;

  /** 写库批大小 */
  @Value("${app.ingest.batch-size:500}")
  private int batchSize;

  /** 批处理刷新周期（毫秒） */
  @Value("${app.ingest.flush-interval-ms:200}")
  private int flushIntervalMs;

  /** 心跳 last_seen 更新节流（毫秒） */
  @Value("${app.ingest.heartbeat-touch-ms:30000}")
  private long heartbeatTouchMs;

  private final MqttGateway mqtt;
  private final DeviceMetaCache deviceMetaCache;
  private final JdbcTemplate jdbc;
  private final ObjectMapper om = new ObjectMapper();

  private final BlockingQueue<Row> rows = new ArrayBlockingQueue<>(200_000);
  private final ScheduledExecutorService retryScheduler =
      Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "mqtt-ingest-retry");
        t.setDaemon(true);
        return t;
      });

  private final AtomicBoolean started = new AtomicBoolean(false);
  private final AtomicBoolean writerStarted = new AtomicBoolean(false);

  // deviceId -> last touch ms
  private final ConcurrentHashMap<Long, Long> lastTouch = new ConcurrentHashMap<>();

  public MqttIngestService(MqttGateway mqtt, DeviceMetaCache deviceMetaCache, JdbcTemplate jdbc,
                       DeviceRealtimeHub hub, DeviceShadowCache shadow, com.temp.iot.mapper.DeviceCommandMapper cmdMapper) {
    this.mqtt = mqtt;
    this.deviceMetaCache = deviceMetaCache;
    this.jdbc = jdbc;
    this.hub = hub;
    this.shadow = shadow;
    this.cmdMapper = cmdMapper;
  }

  record Row(long deviceId, Instant ts, String type, String payloadJson, boolean telemetry) {}

  public void startAsync() {
    if (!enabled) return;
    if (!started.compareAndSet(false, true)) return;

    startWriterIfNeeded();

    retryScheduler.scheduleWithFixedDelay(() -> {
      if (!enabled) return;
      try {
        mqtt.subscribe(topicFilter, (topic, payload) -> {
          // 队列满则丢弃，避免阻塞 Netty 线程
          try {
            handleIncoming(topic, payload);
          } catch (Exception ignored) {}
        }).join();
        // subscribe 成功后无需反复重试
        throw new CancellationException("subscribed"); // trick: stop schedule
      } catch (CancellationException ok) {
        // subscribed: stop scheduler loop
        retryScheduler.shutdown();
      } catch (Throwable e) {
        if (failFast) throw new RuntimeException("MQTT subscribe failed (fail-fast)", e);
        System.err.println("[MQTT] subscribe failed, will retry: " + e.getMessage());
      }
    }, 0, Math.max(3, retrySeconds), TimeUnit.SECONDS);
  }

  private void startWriterIfNeeded() {
    if (!writerStarted.compareAndSet(false, true)) return;
    Thread t = new Thread(this::writerLoop, "mqtt-ingest-writer");
    t.setDaemon(true);
    t.start();
  }

  private void handleIncoming(String topic, byte[] payload) throws Exception {
    // topic: v1/{productKey}/{deviceId}/up
    var parts = topic.split("/");
    if (parts.length < 4) return;
    String productKey = parts[1];
    String deviceIdStr = parts[2];

    var dmOpt = deviceMetaCache.get(productKey, deviceIdStr);
    if (dmOpt.isEmpty()) return; // 未注册设备直接忽略（也避免打 DB）

    long devId = dmOpt.get().id();

    JsonNode root = om.readTree(payload);
    String type = root.path("type").asText("telemetry");
    long tsMs = root.path("ts").asLong(System.currentTimeMillis());
    Instant ts = Instant.ofEpochMilli(tsMs);

    boolean telemetry = !"heartbeat".equals(type);

    String json = new String(payload, StandardCharsets.UTF_8);

    // 提取 metrics（用于 shadow + 实时推送）
    java.util.Map<String, Object> metrics = new java.util.HashMap<>();
    try {
      JsonNode m = root.path("metrics");
      if (m != null && m.isObject()) {
        m.fields().forEachRemaining(e -> {
          JsonNode v = e.getValue();
          if (v.isNumber()) metrics.put(e.getKey(), v.numberValue());
          else if (v.isBoolean()) metrics.put(e.getKey(), v.booleanValue());
          else metrics.put(e.getKey(), v.asText());
        });
      }
    } catch (Exception ignored) {}

    shadow.put(devId, ts, type, metrics, json);

    if ("cmd_ack".equals(type)) {
      long cmdId = root.path("metrics").path("cmdId").asLong(0);
      boolean ok = root.path("metrics").path("ok").asBoolean(true);
      if (cmdId > 0) {
        var cmd = cmdMapper.selectById(cmdId);
        if (cmd != null) {
          cmd.status = ok ? "ACKED" : "REJECTED";
          cmdMapper.updateById(cmd);
        }
      }
    }

    hub.publish(new com.temp.iot.api.dto.RealtimeEvent(type, ts, devId, metrics, json));

    // 1) online/last_seen 更新节流

    touchDevice(devId, telemetry);

    // 2) device_data 入队（批量写）
    rows.offer(new Row(devId, ts, type, json, telemetry));
  }

  private void touchDevice(long devId, boolean telemetry) {
    Instant now = Instant.now();
    long nowMs = now.toEpochMilli();

    boolean doTouch = telemetry;
    if (!telemetry) {
      Long last = lastTouch.get(devId);
      doTouch = (last == null) || (nowMs - last >= heartbeatTouchMs);
    }
    if (!doTouch) return;

    lastTouch.put(devId, nowMs);

    if (telemetry) {
      jdbc.update("UPDATE device SET online=1, last_seen_at=?, last_telemetry_at=? WHERE id=?",
          Timestamp.from(now), Timestamp.from(now), devId);
    } else {
      jdbc.update("UPDATE device SET online=1, last_seen_at=? WHERE id=?",
          Timestamp.from(now), devId);
    }
  }

  private void writerLoop() {
    List<Row> buf = new ArrayList<>(batchSize);
    long lastFlush = System.currentTimeMillis();

    while (enabled) {
      try {
        Row r = rows.poll(50, TimeUnit.MILLISECONDS);
        if (r != null) buf.add(r);

        long now = System.currentTimeMillis();
        boolean timeToFlush = (now - lastFlush) >= flushIntervalMs;
        boolean sizeToFlush = buf.size() >= batchSize;

        if ((timeToFlush || sizeToFlush) && !buf.isEmpty()) {
          flush(buf);
          buf.clear();
          lastFlush = now;
        }
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
        break;
      } catch (Exception e) {
        System.err.println("[MQTT] batch write failed: " + e.getMessage());
      }
    }

    // final flush
    if (!buf.isEmpty()) {
      try { flush(buf); } catch (Exception ignored) {}
    }
  }

  private void flush(List<Row> buf) {
    jdbc.batchUpdate("INSERT INTO device_data(device_id, ts, type, payload_json) VALUES(?,?,?,?)",
        buf,
        buf.size(),
        (ps, r) -> {
          ps.setLong(1, r.deviceId());
          ps.setTimestamp(2, Timestamp.from(r.ts()));
          ps.setString(3, r.type());
          ps.setString(4, r.payloadJson());
        });
  }

  @PreDestroy
  public void shutdown() {
    enabled = false;
    try { retryScheduler.shutdownNow(); } catch (Exception ignored) {}
  }
}
