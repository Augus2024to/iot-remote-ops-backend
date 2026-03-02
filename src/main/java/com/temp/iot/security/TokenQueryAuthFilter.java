package com.temp.iot.security;

import com.temp.iot.domain.RoleCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 用于 SSE/EventSource：浏览器无法自定义 Authorization Header，
 * 因此允许通过 query 参数 token 注入认证信息（仅限 /realtime）。
 */
@Component
public class TokenQueryAuthFilter extends OncePerRequestFilter {

  private final JwtUtil jwt;

  public TokenQueryAuthFilter(JwtUtil jwt) {
    this.jwt = jwt;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
      throws ServletException, IOException {

    if (SecurityContextHolder.getContext().getAuthentication() == null) {
      String token = req.getParameter("token");
      if (token != null && !token.isBlank()) {
        try {
          var claims = jwt.parse(token);
          var username = claims.getSubject();
          var userId = ((Number) claims.get("uid")).longValue();
          var role = RoleCode.valueOf((String) claims.get("role"));
          Long dealerId = claims.get("dealerId") == null ? null : ((Number) claims.get("dealerId")).longValue();

          var principal = new AuthPrincipal(userId, username, role, dealerId);
          var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
          var auth = new UsernamePasswordAuthenticationToken(principal, token, authorities);
          SecurityContextHolder.getContext().setAuthentication(auth);
        } catch (Exception ignored) {
          // ignore invalid token
        }
      }
    }
    chain.doFilter(req, resp);
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String uri = request.getRequestURI();
    return uri == null || !uri.contains("/realtime");
  }
}
