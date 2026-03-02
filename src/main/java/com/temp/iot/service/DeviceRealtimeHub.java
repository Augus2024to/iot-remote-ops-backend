package com.temp.iot.service;

import com.temp.iot.api.dto.RealtimeEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class DeviceRealtimeHub {

  private final ConcurrentHashMap<Long, CopyOnWriteArrayList<SseEmitter>> subs = new ConcurrentHashMap<>();
  private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
    Thread t = new Thread(r, "sse-heartbeat");
    t.setDaemon(true);
    return t;
  });

  public DeviceRealtimeHub() {
    heartbeat.scheduleWithFixedDelay(() -> {
      for (var e : subs.entrySet()) {
        for (var em : e.getValue()) {
          try { em.send(SseEmitter.event().comment("hb " + Instant.now())); }
          catch (Exception ex) { safeRemove(e.getKey(), em); }
        }
      }
    }, 25, 25, TimeUnit.SECONDS);
  }

  public SseEmitter subscribe(long deviceId) {
    SseEmitter em = new SseEmitter(0L);
    subs.computeIfAbsent(deviceId, k -> new CopyOnWriteArrayList<>()).add(em);
    em.onCompletion(() -> safeRemove(deviceId, em));
    em.onTimeout(() -> safeRemove(deviceId, em));
    em.onError(ex -> safeRemove(deviceId, em));
    return em;
  }

  public void publish(RealtimeEvent evt) {
    var list = subs.get(evt.deviceId);
    if (list == null || list.isEmpty()) return;
    for (var em : list) {
      try {
        em.send(SseEmitter.event().name("device").id(String.valueOf(System.nanoTime())).data(evt));
      } catch (IOException | IllegalStateException ex) {
        safeRemove(evt.deviceId, em);
      }
    }
  }

  private void safeRemove(long deviceId, SseEmitter em) {
    var list = subs.get(deviceId);
    if (list != null) {
      list.remove(em);
      if (list.isEmpty()) subs.remove(deviceId);
    }
    try { em.complete(); } catch (Exception ignored) {}
  }
}
