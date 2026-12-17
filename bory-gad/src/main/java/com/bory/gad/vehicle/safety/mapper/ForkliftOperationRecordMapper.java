package com.bory.gad.vehicle.safety.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.safety.domain.ForkliftOperationRecord;
import org.apache.ibatis.annotations.Mapper;

/** 叉车操作运行记录 Mapper（gad_forklift_operation_record）。 */
@Mapper
public interface ForkliftOperationRecordMapper extends BaseMapper<ForkliftOperationRecord> {
}
