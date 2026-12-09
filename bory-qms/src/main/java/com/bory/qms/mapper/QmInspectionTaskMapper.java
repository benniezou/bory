package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionTask;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量检验任务 Mapper，对应数据库表 qm_inspection_task
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionTaskMapper extends BaseMapper<QmInspectionTask>
{
}
