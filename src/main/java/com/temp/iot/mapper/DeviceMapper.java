package com.temp.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.temp.iot.domain.Device;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DeviceMapper extends BaseMapper<Device> {
}
