package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.PmProjectTaskDependency;
import com.bory.pm.domain.dto.PmTaskActionDTO;
import com.bory.pm.domain.dto.PmTaskDependencyDTO;
import com.bory.pm.domain.dto.PmTaskSaveDTO;
import com.bory.pm.domain.vo.PmTaskDetailVO;
import java.util.List;

/**
 * 项目任务服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectTaskService
{
    IPage<PmProjectTask> pageTasks(Page<PmProjectTask> page, PmProjectTask query);

    PmTaskDetailVO getTaskDetail(Long id);

    /** 项目任务树（按 sort_order 排序的平铺列表，前端组树） */
    List<PmProjectTask> listProjectTasks(Long projectId);

    Long createTask(PmTaskSaveDTO dto);

    boolean updateTask(PmTaskSaveDTO dto);

    boolean deleteTasks(Long[] ids);

    /** 任务状态推进 START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/CANCEL */
    boolean action(Long id, PmTaskActionDTO dto);

    Long addDependency(PmTaskDependencyDTO dto);

    boolean removeDependency(Long id);

    List<PmProjectTaskDependency> listDependencies(Long projectId);

    /** 成员个人责任状态推进：COMPLETED 完成 / WITHDRAWN 退出 */
    boolean updateMemberStatus(Long taskId, Long memberId, String memberStatus, String remark);
}
