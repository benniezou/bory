package com.bory.gad.vehicle.history.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.history.domain.VehicleBusinessHistory;
import org.apache.ibatis.annotations.Mapper;

/** 车辆业务历史 Mapper（gad_vehicle_business_history，只追加）。 */
@Mapper
public interface VehicleBusinessHistoryMapper extends BaseMapper<VehicleBusinessHistory> {
}
