package com.bory.gad.vehicle.safety.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.safety.domain.VehicleException;
import org.apache.ibatis.annotations.Mapper;

/** 车辆异常及故障登记 Mapper（gad_vehicle_exception）。 */
@Mapper
public interface VehicleExceptionMapper extends BaseMapper<VehicleException> {
}
