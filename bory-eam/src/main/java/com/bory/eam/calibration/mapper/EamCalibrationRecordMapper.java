package com.bory.eam.calibration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.calibration.domain.EamCalibrationRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 设备校准台账 Mapper。
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface EamCalibrationRecordMapper extends BaseMapper<EamCalibrationRecord>
{
}
