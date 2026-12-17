package com.bory.gad.vehicle.archive.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.archive.domain.VehicleCheckRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 车辆日常安全检查记录 Mapper（gad_vehicle_check_record）。
 */
@Mapper
public interface VehicleCheckRecordMapper extends BaseMapper<VehicleCheckRecord> {
}
