package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验执行单/复检轮次 Mapper，对应数据库表 qm_inspection_order
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionOrderMapper extends BaseMapper<QmInspectionOrder>
{
}
