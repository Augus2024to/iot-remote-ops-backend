package com.temp.iot.api.dto;

import java.util.List;

/**
 * 简单分页响应（避免直接暴露 MyBatis-Plus 的 Page 结构）
 */
public class PageResp<T> {
  public long page;
  public long size;
  public long total;
  public List<T> records;

  public PageResp() {}

  public PageResp(long page, long size, long total, List<T> records) {
    this.page = page;
    this.size = size;
    this.total = total;
    this.records = records;
  }
}
