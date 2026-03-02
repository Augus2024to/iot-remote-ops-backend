package com.temp.iot.api;

import com.temp.iot.api.dto.LoginReq;
import com.temp.iot.api.dto.LoginResp;
import com.temp.iot.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/login")
  public LoginResp login(@Valid @RequestBody LoginReq req) {
    return authService.login(req.username, req.password);
  }
}
