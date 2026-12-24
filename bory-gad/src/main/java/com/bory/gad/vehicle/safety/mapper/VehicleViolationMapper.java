package com.bory.gad.vehicle.safety.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.safety.domain.VehicleViolation;
import org.apache.ibatis.annotations.Mapper;

/** 车辆违章记录 Mapper（gad_vehicle_violation）。 */
@Mapper
public interface VehicleViolationMapper extends BaseMapper<VehicleViolation> {
}
