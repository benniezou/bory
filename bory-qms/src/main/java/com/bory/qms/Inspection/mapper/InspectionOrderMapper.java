package com.bory.qms.Inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.Inspection.domain.InspectionOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验执行单/复检轮次 Mapper，对应数据库表 qm_inspection_order
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface InspectionOrderMapper extends BaseMapper<InspectionOrder>
{
}
