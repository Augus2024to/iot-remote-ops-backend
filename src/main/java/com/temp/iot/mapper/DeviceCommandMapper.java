package com.temp.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.temp.iot.domain.DeviceCommand;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DeviceCommandMapper extends BaseMapper<DeviceCommand> {
}
