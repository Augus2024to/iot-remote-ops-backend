package com.temp.iot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.HashMap;

/**
 * MQTT 指令下发（Netty-based client, async publish）
 */
@Component
public class MqttPublisher {

  private final MqttGateway mqtt;
  private final ObjectMapper om = new ObjectMapper();

  public MqttPublisher(MqttGateway mqtt) {
    this.mqtt = mqtt;
  }

  public void publishCommand(String productKey, String deviceId, String command, String paramsJson, Long cmdId) throws Exception {
    String topic = "v1/" + productKey + "/" + deviceId + "/down";

    var payload = new HashMap<String, Object>();
    payload.put("type", "command");
    payload.put("cmdId", cmdId);
    payload.put("command", command);
    payload.put("paramsJson", paramsJson == null ? "{}" : paramsJson);
    payload.put("ts", System.currentTimeMillis());

    byte[] bytes = om.writeValueAsBytes(payload);
    // fire-and-forget（10k 设备下发也不会阻塞 Tomcat 线程）
    mqtt.publish(topic, bytes);
  }
}
