package com.temp.iot.service;

import com.temp.iot.domain.Dealer;
import com.temp.iot.domain.Device;
import com.temp.iot.domain.DeviceCommand;
import com.temp.iot.mapper.DealerMapper;
import com.temp.iot.mapper.DeviceCommandMapper;
import com.temp.iot.mapper.DeviceMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class DeviceService {
  private final DeviceMapper deviceMapper;
  private final DealerMapper dealerMapper;
  private final PasswordEncoder encoder;
  private final DeviceCommandMapper cmdMapper;
  private final MqttPublisher mqttPublisher;

  public DeviceService(DeviceMapper deviceMapper, DealerMapper dealerMapper, PasswordEncoder encoder,
                       DeviceCommandMapper cmdMapper, MqttPublisher mqttPublisher) {
    this.deviceMapper = deviceMapper;
    this.dealerMapper = dealerMapper;
    this.encoder = encoder;
    this.cmdMapper = cmdMapper;
    this.mqttPublisher = mqttPublisher;
  }

  public Device getDevice(Long id) {
    var d = deviceMapper.selectById(id);
    if (d == null) throw new IllegalArgumentException("device not found");
    if (d.dealerId != null) d.dealer = dealerMapper.selectById(d.dealerId);
    return d;
  }

  @Transactional
  public Device createDevice(String productKey, String deviceId, String secretPlain, Long dealerId, String alias) {
    var exists = deviceMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Device>()
        .eq("product_key", productKey)
        .eq("device_id", deviceId));
    if (exists != null && exists > 0) throw new IllegalArgumentException("device already exists");

    Dealer dealer = dealerMapper.selectById(dealerId);
    if (dealer == null) throw new IllegalArgumentException("dealer not found");

    var d = new Device();
    d.productKey = productKey;
    d.deviceId = deviceId;
    d.secretHash = encoder.encode(secretPlain);
    d.dealerId = dealerId;
    d.alias = alias;
    d.online = false;
    d.lastSeenAt = null;
    d.lastTelemetryAt = null;
    deviceMapper.insert(d);

    d.dealer = dealer;
    return d;
  }

  @Transactional
  public com.temp.iot.api.dto.DeviceResp toResp(Device d) {
  var r = new com.temp.iot.api.dto.DeviceResp();
  r.id = d.id;
  r.productKey = d.productKey;
  r.deviceId = d.deviceId;
  r.dealerId = d.dealerId;
  if (d.dealerId != null) {
    var dealer = dealerMapper.selectById(d.dealerId);
    if (dealer != null) r.dealer = new com.temp.iot.api.dto.DeviceResp.DealerMini(dealer.id, dealer.code, dealer.name);
  }
  r.alias = d.alias;
  r.online = java.lang.Boolean.TRUE.equals(d.online);
  r.lastSeenAt = d.lastSeenAt;
  r.lastTelemetryAt = d.lastTelemetryAt;
  r.createdAt = d.createdAt;
  r.updatedAt = d.updatedAt;
  return r;
}

public DeviceCommand sendCommand(Device device, String command, String paramsJson) {
    var cmd = new DeviceCommand();
    cmd.devicePkId = device.id;
    cmd.command = command;
    cmd.paramsJson = paramsJson;
    cmd.status = "PENDING";
    cmdMapper.insert(cmd);

    try {
      mqttPublisher.publishCommand(device.productKey, device.deviceId, command, paramsJson, cmd.id);
      cmd.sentAt = Instant.now();
      cmd.status = "SENT";
    } catch (Exception e) {
      cmd.status = "FAILED";
    }
    cmdMapper.updateById(cmd);
    return cmd;
  }

  public void touchOnline(Long devicePkId, boolean telemetry) {
    var now = Instant.now();
    var uw = new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Device>()
        .eq("id", devicePkId)
        .set("online", true)
        .set("last_seen_at", now);

    if (telemetry) uw.set("last_telemetry_at", now);
    deviceMapper.update(null, uw);
  }
}
