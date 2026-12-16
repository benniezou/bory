package com.bory.qms.Inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.Inspection.domain.InspectionDefect;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验发现的缺陷明细 Mapper，对应数据库表 qm_inspection_defect
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface InspectionDefectMapper extends BaseMapper<InspectionDefect>
{
}
