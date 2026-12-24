package com.bory.gad.vehicle.safety.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.safety.domain.VehicleAccident;
import org.apache.ibatis.annotations.Mapper;

/** 车辆事故记录 Mapper（gad_vehicle_accident）。 */
@Mapper
public interface VehicleAccidentMapper extends BaseMapper<VehicleAccident> {
}
