package com.temp.iot.service;

import com.temp.iot.api.dto.LoginResp;
import com.temp.iot.mapper.DealerMapper;
import com.temp.iot.mapper.UserMapper;
import com.temp.iot.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;

@Service
public class AuthService {
  private final UserMapper userMapper;
  private final DealerMapper dealerMapper;
  private final PasswordEncoder encoder;
  private final JwtUtil jwt;

  public AuthService(UserMapper userMapper, DealerMapper dealerMapper, PasswordEncoder encoder, JwtUtil jwt) {
    this.userMapper = userMapper;
    this.dealerMapper = dealerMapper;
    this.encoder = encoder;
    this.jwt = jwt;
  }

  public LoginResp login(String username, String password) {
    var user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.temp.iot.domain.AppUser>()
        .eq("username", username));
    if (user == null || user.active == null || !user.active || !encoder.matches(password, user.passwordHash)) {
      throw new IllegalArgumentException("用户名或密码错误");
    }

    if (user.dealerId != null) {
      user.dealer = dealerMapper.selectById(user.dealerId);
    }

    var claims = new HashMap<String, Object>();
    claims.put("uid", user.id);
    claims.put("role", user.role.name());
    claims.put("dealerId", user.dealerId);

    var token = jwt.issue(user.username, claims);
    return new LoginResp(token, user.role.name(), user.dealerId);
  }
}
