package com.temp.iot.api;

import com.temp.iot.api.dto.DealerCreateReq;
import com.temp.iot.domain.Dealer;
import com.temp.iot.service.DealerService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dealers")
public class DealerController {
  private final DealerService dealerService;

  public DealerController(DealerService dealerService) {
    this.dealerService = dealerService;
  }

  @GetMapping
  @PreAuthorize("hasRole('MANUFACTURER_ADMIN')")
  public List<Dealer> list() {
    return dealerService.list();
  }

  @PostMapping
  @PreAuthorize("hasRole('MANUFACTURER_ADMIN')")
  public Dealer create(@Valid @RequestBody DealerCreateReq req) {
    return dealerService.create(req.code, req.name);
  }
}
