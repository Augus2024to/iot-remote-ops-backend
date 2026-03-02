package com.temp.iot.api;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.temp.iot.api.dto.CommandReq;
import com.temp.iot.api.dto.DeviceCreateReq;
import com.temp.iot.api.dto.DeviceResp;
import com.temp.iot.api.dto.PageResp;
import com.temp.iot.domain.Device;
import com.temp.iot.domain.DeviceData;
import com.temp.iot.mapper.DealerMapper;
import com.temp.iot.mapper.DeviceDataMapper;
import com.temp.iot.mapper.DeviceMapper;
import com.temp.iot.security.AuthPrincipal;
import com.temp.iot.service.DeviceService;
import com.temp.iot.service.DeviceRealtimeHub;
import com.temp.iot.service.DeviceShadowCache;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

  private final DeviceMapper deviceMapper;
  private final DealerMapper dealerMapper;
  private final DeviceDataMapper dataMapper;
  private final DeviceService deviceService;
  private final DeviceRealtimeHub hub;
  private final DeviceShadowCache shadow;

  public DeviceController(DeviceMapper deviceMapper, DealerMapper dealerMapper, DeviceDataMapper dataMapper, DeviceService deviceService, DeviceRealtimeHub hub, DeviceShadowCache shadow) {
    this.deviceMapper = deviceMapper;
    this.dealerMapper = dealerMapper;
    this.dataMapper = dataMapper;
    this.deviceService = deviceService;
    this.hub = hub;
    this.shadow = shadow;
  }

  private static DeviceResp toResp(Device d, DeviceResp.DealerMini dealerMini) {
    DeviceResp r = new DeviceResp();
    r.id = d.id;
    r.productKey = d.productKey;
    r.deviceId = d.deviceId;
    r.dealerId = d.dealerId;
    r.dealer = dealerMini;
    r.alias = d.alias;
    r.online = d.online;
    r.lastSeenAt = d.lastSeenAt;
    r.lastTelemetryAt = d.lastTelemetryAt;
    r.createdAt = d.createdAt;
    r.updatedAt = d.updatedAt;
    return r;
  }

  /**
   * 设备分页列表
   * - 经销商：强制只看自己的 dealer_id
   * - 厂商：可看全量；可用 dealerId 精确筛选
   * - q：模糊搜索（device_id / product_key / alias）
   * - online：true/false 筛选在线状态
   * - includeDealer：是否返回 dealer 的简要信息（厂商建议用 true；经销商一般用 false 即可）
   */
  @GetMapping
  public PageResp<DeviceResp> page(@AuthenticationPrincipal AuthPrincipal p,
                                   @RequestParam(name="page", defaultValue = "1") long page,
                                   @RequestParam(name="size", defaultValue = "20") long size,
                                   @RequestParam(name="q", required = false) String q,
                                   @RequestParam(name="online", required = false) Boolean online,
                                   @RequestParam(name="dealerId", required = false) Long dealerId,
                                   @RequestParam(name="includeDealer", defaultValue = "false") boolean includeDealer) {
    if (p == null) throw new IllegalStateException("unauth");

    if (page < 1) page = 1;
    if (size < 1) size = 20;
    if (size > 200) size = 200; // 防止一次拉太多

    QueryWrapper<Device> qw = new QueryWrapper<Device>().orderByDesc("id");

    // 数据隔离：经销商强制 dealer_id = 自己
    if (!p.isManufacturer()) {
      qw.eq("dealer_id", p.dealerId);
      includeDealer = false; // 经销商无需返回 dealer 信息（可按需改）
    } else {
      // 厂商可选筛选
      if (dealerId != null) qw.eq("dealer_id", dealerId);
    }

    if (online != null) qw.eq("online", online ? 1 : 0);

    String kw = q == null ? "" : q.trim();
    if (!kw.isEmpty()) {
      qw.and(w -> w.like("device_id", kw).or().like("product_key", kw).or().like("alias", kw));
    }

    Page<Device> mpPage = new Page<>(page, size);
    Page<Device> res = deviceMapper.selectPage(mpPage, qw);

    Map<Long, DeviceResp.DealerMini> dealerMap;
    if (includeDealer) {
      Set<Long> ids = res.getRecords().stream().map(d -> d.dealerId).filter(Objects::nonNull).collect(Collectors.toSet());
      if (!ids.isEmpty()) {
        dealerMap = dealerMapper.selectBatchIds(ids).stream()
            .collect(Collectors.toMap(d -> d.id, d -> new DeviceResp.DealerMini(d.id, d.code, d.name), (a,b)->a));
      } else {
        dealerMap = Collections.emptyMap();
      }
    } else {
      dealerMap = Collections.emptyMap();
    }

    List<DeviceResp> records = res.getRecords().stream()
        .map(d -> toResp(d, dealerMap.get(d.dealerId)))
        .toList();

    return new PageResp<>(res.getCurrent(), res.getSize(), res.getTotal(), records);
  }

  @GetMapping("/{id}")
  public DeviceResp get(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
    var d = deviceService.getDevice(id);
    if (p == null) throw new IllegalStateException("unauth");
    if (!p.isManufacturer()) {
      if (d.dealerId == null || !d.dealerId.equals(p.dealerId)) throw new IllegalArgumentException("forbidden");
    }

    DeviceResp.DealerMini mini = null;
    if (d.dealer != null) mini = new DeviceResp.DealerMini(d.dealer.id, d.dealer.code, d.dealer.name);
    return toResp(d, mini);
  }

  @PostMapping
  @PreAuthorize("hasRole('MANUFACTURER_ADMIN')")
  public DeviceResp create(@Valid @RequestBody DeviceCreateReq req) {
    var d = deviceService.createDevice(req.productKey, req.deviceId, req.deviceSecret, req.dealerId, req.alias);
    DeviceResp.DealerMini mini = null;
    if (d.dealer != null) mini = new DeviceResp.DealerMini(d.dealer.id, d.dealer.code, d.dealer.name);
    return toResp(d, mini);
  }

  @PostMapping("/{id}/commands")
  public Object command(@PathVariable Long id, @Valid @RequestBody CommandReq req, @AuthenticationPrincipal AuthPrincipal p) {
    var device = deviceService.getDevice(id);
    if (p == null) throw new IllegalStateException("unauth");
    if (!p.isManufacturer()) {
      if (device.dealerId == null || !device.dealerId.equals(p.dealerId)) throw new IllegalArgumentException("forbidden");
    }
    return deviceService.sendCommand(device, req.command, req.paramsJson);
  }

  @GetMapping("/{id}/data")
  public List<DeviceData> data(@PathVariable Long id,
                               @RequestParam(name="fromMs", required = false) Long fromMs,
                               @RequestParam(name="toMs", required = false) Long toMs,
                               @AuthenticationPrincipal AuthPrincipal p) {
    var device = deviceService.getDevice(id);
    if (p == null) throw new IllegalStateException("unauth");
    if (!p.isManufacturer()) {
      if (device.dealerId == null || !device.dealerId.equals(p.dealerId)) throw new IllegalArgumentException("forbidden");
    }

    var now = Instant.now();
    var from = fromMs == null ? now.minusSeconds(3600) : Instant.ofEpochMilli(fromMs);
    var to = toMs == null ? now.plusSeconds(1) : Instant.ofEpochMilli(toMs);

    var qw = new QueryWrapper<DeviceData>()
        .eq("device_id", device.id)
        .ge("ts", from)
        .lt("ts", to)
        .orderByDesc("ts");
    return dataMapper.selectList(qw);
  }

@GetMapping("/{id}/shadow")
public Object shadow(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
  var device = deviceService.getDevice(id);
  if (p == null) throw new IllegalStateException("unauth");
  if (!p.isManufacturer()) {
    if (device.dealerId == null || !device.dealerId.equals(p.dealerId)) throw new IllegalArgumentException("forbidden");
  }
  return shadow.get(device.id).orElse(null);
}

@GetMapping(path = "/{id}/realtime", produces = "text/event-stream")
public SseEmitter realtime(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
  var device = deviceService.getDevice(id);
  if (p == null) throw new IllegalStateException("unauth");
  if (!p.isManufacturer()) {
    if (device.dealerId == null || !device.dealerId.equals(p.dealerId)) throw new IllegalArgumentException("forbidden");
  }

  var em = hub.subscribe(device.id);

  try {
    var snap = java.util.Map.of(
        "type", "snapshot",
        "ts", java.time.Instant.now().toString(),
        "device", deviceService.toResp(device),
        "shadow", shadow.get(device.id).orElse(null)
    );
    em.send(SseEmitter.event().name("device").data(snap));
  } catch (Exception ignored) {}

  return em;
}

}
