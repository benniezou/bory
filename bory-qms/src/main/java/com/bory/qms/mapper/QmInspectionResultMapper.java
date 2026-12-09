package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionResult;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验测量结果明细 Mapper，对应数据库表 qm_inspection_result
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionResultMapper extends BaseMapper<QmInspectionResult>
{
}
