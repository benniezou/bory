package com.bory.gad.vehicle.operation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import org.apache.ibatis.annotations.Mapper;

/** 车辆能源补给记录 Mapper。 */
@Mapper
public interface VehicleEnergyRecordMapper extends BaseMapper<VehicleEnergyRecord> {
}
