package com.temp.iot.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 统一异常处理：
 * - unauth -> 401（前端可按 401 跳转登录）
 * - forbidden -> 403
 * - 其它 -> 400/500 由 Spring 默认处理或这里兜底
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(IllegalStateException.class)
  public ResponseEntity<?> handleIllegalState(IllegalStateException e) {
    if ("unauth".equalsIgnoreCase(e.getMessage())) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("error", "unauthorized", "message", "请先登录"));
    }
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(Map.of("error", "bad_request", "message", e.getMessage()));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<?> handleIllegalArgument(IllegalArgumentException e) {
    if ("forbidden".equalsIgnoreCase(e.getMessage())) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(Map.of("error", "forbidden", "message", "无权限访问该资源"));
    }
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(Map.of("error", "bad_request", "message", e.getMessage()));
  }
}
