package com.bory.gad.vehicle.archive.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.archive.domain.VehicleInspection;
import org.apache.ibatis.annotations.Mapper;

/**
 * 车辆年检记录 Mapper（gad_vehicle_inspection）。
 */
@Mapper
public interface VehicleInspectionMapper extends BaseMapper<VehicleInspection> {
}
