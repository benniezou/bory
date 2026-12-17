package com.bory.gad.vehicle.archive.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.archive.domain.VehicleInsurance;
import org.apache.ibatis.annotations.Mapper;

/**
 * 车辆保险 Mapper（gad_vehicle_insurance）。
 */
@Mapper
public interface VehicleInsuranceMapper extends BaseMapper<VehicleInsurance> {
}
