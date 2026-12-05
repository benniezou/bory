package com.bory.eam.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.dto.EamMaintenanceCompleteDTO;
import java.util.List;

/**
 * 设备保养任务服务。
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IEamMaintenanceTaskService
{
    /** 保养任务列表（逾期实时计算，不落库） */
    List<EamMaintenanceTask> selectEamMaintenanceTaskList(EamMaintenanceTask query);

    /** 保养任务分页列表（逾期实时计算，不落库） */
    IPage<EamMaintenanceTask> pageEamMaintenanceTaskList(Page<EamMaintenanceTask> page, EamMaintenanceTask query);

    /** 任务详情 */
    EamMaintenanceTask selectById(Long id);

    /** 新建任务：编码引擎发号 + 设备快照，初始 SCHEDULED */
    int insertEamMaintenanceTask(EamMaintenanceTask task);

    /** 编辑任务（级别/计划日期/执行人/清单/备注；已完工不允许改计划日期） */
    int updateEamMaintenanceTask(EamMaintenanceTask task);

    /** 删除任务（仅计划中可删） */
    int deleteEamMaintenanceTaskByIds(Long[] ids);

    /** 开始执行：SCHEDULED → EXECUTING，设备置保养中 */
    void startTask(Long id);

    /** 完工：EXECUTING → COMPLETED，回写工时/完工时间，设备恢复运行 */
    void completeTask(Long id, EamMaintenanceCompleteDTO dto);
}
