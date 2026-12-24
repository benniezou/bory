package com.bory.gad.vehicle.cost.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenanceLine;
import org.apache.ibatis.annotations.Mapper;

/** 车辆维修保养项目明细 Mapper（gad_vehicle_maintenance_line）。 */
@Mapper
public interface VehicleMaintenanceLineMapper extends BaseMapper<VehicleMaintenanceLine> {
}
