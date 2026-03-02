package com.temp.iot.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

public class JwtUtil {
  private final byte[] keyBytes;
  private final long ttlSeconds;

  public JwtUtil(String secret, long ttlSeconds) {
    if (secret == null || secret.length() < 32) {
      throw new IllegalArgumentException("jwt-secret must be at least 32 chars");
    }
    this.keyBytes = secret.getBytes(StandardCharsets.UTF_8);
    this.ttlSeconds = ttlSeconds;
  }

  public String issue(String subject, Map<String, Object> claims) {
    var now = Instant.now();
    var exp = now.plusSeconds(ttlSeconds);
    return Jwts.builder()
        .subject(subject)
        .issuedAt(Date.from(now))
        .expiration(Date.from(exp))
        .claims(claims)
        .signWith(Keys.hmacShaKeyFor(keyBytes))
        .compact();
  }

  public io.jsonwebtoken.Claims parse(String token) {
    return Jwts.parser()
        .verifyWith(Keys.hmacShaKeyFor(keyBytes))
        .build()
        .parseSignedClaims(token)
        .getPayload();
  }
}
