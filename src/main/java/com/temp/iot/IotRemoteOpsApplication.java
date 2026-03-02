package com.temp.iot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableAsync
@MapperScan("com.temp.iot.mapper")
public class IotRemoteOpsApplication {
  public static void main(String[] args) {
    SpringApplication.run(IotRemoteOpsApplication.class, args);
  }
}
