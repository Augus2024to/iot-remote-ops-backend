package com.temp.iot.config;

import com.temp.iot.service.MqttGateway;
import com.temp.iot.service.MqttIngestService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 在 Spring Boot 完全启动后再启动 MQTT（避免 broker 不可达导致服务端口不可用）
 */
@Component
public class MqttStartup {

  private final MqttGateway mqtt;
  private final MqttIngestService ingest;

  public MqttStartup(MqttGateway mqtt, MqttIngestService ingest) {
    this.mqtt = mqtt;
    this.ingest = ingest;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onReady() {
    // 非阻塞启动
    mqtt.startIfNeeded();
    ingest.startAsync();
  }
}
