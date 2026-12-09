package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionTaskItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验任务项目及标准/抽样快照 Mapper，对应数据库表 qm_inspection_task_item
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionTaskItemMapper extends BaseMapper<QmInspectionTaskItem>
{
}
