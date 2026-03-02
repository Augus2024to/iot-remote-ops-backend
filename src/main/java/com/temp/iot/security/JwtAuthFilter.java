package com.temp.iot.security;

import com.temp.iot.domain.RoleCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class JwtAuthFilter extends OncePerRequestFilter {
  private final JwtUtil jwtUtil;

  public JwtAuthFilter(JwtUtil jwtUtil) {
    this.jwtUtil = jwtUtil;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String auth = request.getHeader("Authorization");
    if (auth != null && auth.startsWith("Bearer ")) {
      String token = auth.substring(7);
      try {
        var claims = jwtUtil.parse(token);
        var username = claims.getSubject();
        var userId = ((Number) claims.get("uid")).longValue();
        var role = RoleCode.valueOf((String) claims.get("role"));
        Long dealerId = claims.get("dealerId") == null ? null : ((Number) claims.get("dealerId")).longValue();

        var principal = new AuthPrincipal(userId, username, role, dealerId);
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
        var authToken = new UsernamePasswordAuthenticationToken(principal, token, authorities);
        SecurityContextHolder.getContext().setAuthentication(authToken);
      } catch (Exception ignored) {
        // token invalid -> treat as anonymous
      }
    }
    filterChain.doFilter(request, response);
  }
}
