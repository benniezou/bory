package com.bory.qms.Inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.Inspection.domain.InspectionResult;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验测量结果明细 Mapper，对应数据库表 qm_inspection_result
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface InspectionResultMapper extends BaseMapper<InspectionResult>
{
}
