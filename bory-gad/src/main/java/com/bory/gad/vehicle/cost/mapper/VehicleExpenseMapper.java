package com.bory.gad.vehicle.cost.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import org.apache.ibatis.annotations.Mapper;

/** 车辆费用登记 Mapper（gad_vehicle_expense）。 */
@Mapper
public interface VehicleExpenseMapper extends BaseMapper<VehicleExpense> {
}
