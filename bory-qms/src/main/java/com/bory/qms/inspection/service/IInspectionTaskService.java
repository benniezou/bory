package com.bory.qms.inspection.service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.domain.dto.TaskCreateDTO;

/**
 * 检验任务服务（任务项目落标准与抽样快照）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IInspectionTaskService
{
    IPage<InspectionTask> selectPage(Page<InspectionTask> page, InspectionTask query);

    Map<String, Object> detail(Long id);

    InspectionTask getTask(Long id);

    Long createTask(TaskCreateDTO dto, Long userId);

    void assign(Long taskId, Long assigneeId, Long operatorId);

    void cancel(Long taskId, String reason, Long operatorId);
}
