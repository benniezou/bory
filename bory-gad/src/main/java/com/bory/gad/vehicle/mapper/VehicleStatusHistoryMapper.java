package com.bory.gad.vehicle.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.domain.VehicleStatusHistory;
import org.apache.ibatis.annotations.Mapper;

/** 车辆状态历史 Mapper。只 insert 与 select，不提供 update / delete。 */
@Mapper
public interface VehicleStatusHistoryMapper extends BaseMapper<VehicleStatusHistory> {
}
