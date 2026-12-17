package com.bory.gad.affair.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.affair.inspection.domain.InspectionResult;
import org.apache.ibatis.annotations.Mapper;

/** 行政巡检结果明细 Mapper。 */
@Mapper
public interface InspectionResultMapper extends BaseMapper<InspectionResult> {
}
