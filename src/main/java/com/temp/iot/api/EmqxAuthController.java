package com.temp.iot.api;

import com.temp.iot.service.AuthCacheService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * EMQX HTTP AuthN/AuthZ 示例接口（可商用基线）：
 *
 * 设备 CONNECT：
 * - clientid = {productKey}:{deviceId}
 * - username = deviceId（可选）
 * - password = deviceSecret
 *
 * 云端（平台侧）账号：
 * - 使用 app_user 表校验（AuthCacheService 已做缓存）
 *
 * 返回格式（EMQX 5.x）：
 * - {"result":"allow"} / {"result":"deny"}
 */
@RestController
@RequestMapping("/api/emqx")
public class EmqxAuthController {

  private final AuthCacheService cache;

  /**
   * 允许作为云端账号的 username（用于 ACL 放行 v1/#，避免每次 ACL 查库）
   * 注意：仅用于 ACL 放行，认证仍走 /auth（app_user 校验）
   */
  @Value("${app.mqtt.username:}")
  private String cloudUsername;

  public EmqxAuthController(AuthCacheService cache) {
    this.cache = cache;
  }

  public static class AuthReq {
    public String clientid;
    public String username;
    public String password;
    public String ipaddr;
    public String protocol;
  }

  public static class AclReq {
    public String clientid;
    public String username;
    public String ipaddr;
    public String action; // publish/subscribe
    public String topic;
  }

  @PostMapping("/auth")
  public Map<String, Object> auth(@RequestBody AuthReq req) {
    String username = req.username == null ? "" : req.username.trim();
    String password = req.password == null ? "" : req.password;

    // 1) 平台账号（app_user）
    var ua = cache.getUser(username);
    if (ua.isPresent()) {
      boolean ok = cache.verifyUserPassword(ua.get(), password);
      return result(ok);
    }

    // 2) 设备账号（优先从 clientid 解析：{productKey}:{deviceId}）
    String productKey = null;
    String deviceId = null;

    if (req.clientid != null && req.clientid.contains(":")) {
      var arr = req.clientid.split(":", 2);
      productKey = arr[0];
      deviceId = arr[1];
    } else if (!username.isBlank()) {
      // 兼容：若 clientid 不含 productKey，至少尝试用 username 做 deviceId（但必须有 productKey）
      deviceId = username;
    }

    if (productKey == null || productKey.isBlank() || deviceId == null || deviceId.isBlank()) {
      return result(false);
    }

    var da = cache.getDevice(productKey, deviceId);
    if (da.isEmpty()) return result(false);

    boolean ok = cache.verifyDevicePassword(da.get(), password);
    return result(ok);
  }

  @PostMapping("/acl")
  public Map<String, Object> acl(@RequestBody AclReq req) {
    String u = req.username == null ? "" : req.username.trim();

    // 云端账号：允许所有 v1/#（用于平台侧 ingest 与下发）
    if (cloudUsername != null && !cloudUsername.isBlank() && cloudUsername.equals(u)) {
      return result(true);
    }

    // 设备账号：只允许 publish 自己的 up，subscribe 自己的 down
    if (req.clientid == null || !req.clientid.contains(":")) return result(false);
    var arr = req.clientid.split(":", 2);
    String productKey = arr[0];
    String deviceId = arr[1];

    String upTopic = "v1/" + productKey + "/" + deviceId + "/up";
    String downTopic = "v1/" + productKey + "/" + deviceId + "/down";

    boolean allow = false;
    if ("publish".equalsIgnoreCase(req.action)) {
      allow = upTopic.equals(req.topic);
    } else if ("subscribe".equalsIgnoreCase(req.action)) {
      allow = downTopic.equals(req.topic);
    }
    return result(allow);
  }

  private Map<String, Object> result(boolean allow) {
    var m = new HashMap<String, Object>(4);
    m.put("result", allow ? "allow" : "deny");
    m.put("is_superuser", false);
    return m;
  }
}
