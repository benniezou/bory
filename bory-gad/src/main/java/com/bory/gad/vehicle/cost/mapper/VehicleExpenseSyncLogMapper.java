package com.bory.gad.vehicle.cost.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import org.apache.ibatis.annotations.Mapper;

/** 车辆费用归集交接记录 Mapper（gad_vehicle_expense_sync_log）。 */
@Mapper
public interface VehicleExpenseSyncLogMapper extends BaseMapper<VehicleExpenseSyncLog> {
}
