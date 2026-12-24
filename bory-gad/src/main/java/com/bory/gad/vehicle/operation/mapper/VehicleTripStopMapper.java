package com.bory.gad.vehicle.operation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.operation.domain.VehicleTripStop;
import org.apache.ibatis.annotations.Mapper;

/** 车辆行程停靠点 Mapper。 */
@Mapper
public interface VehicleTripStopMapper extends BaseMapper<VehicleTripStop> {
}
