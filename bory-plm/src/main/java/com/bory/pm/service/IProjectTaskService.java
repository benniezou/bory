package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectTaskDependency;
import com.bory.pm.domain.dto.TaskActionDTO;
import com.bory.pm.domain.dto.TaskDependencyDTO;
import com.bory.pm.domain.dto.TaskSaveDTO;
import com.bory.pm.domain.vo.TaskDetailVO;
import java.util.List;

/**
 * 项目任务服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IProjectTaskService
{
    IPage<ProjectTask> pageTasks(Page<ProjectTask> page, ProjectTask query);

    TaskDetailVO getTaskDetail(Long id);

    /** 项目任务树（按 sort_order 排序的平铺列表，前端组树） */
    List<ProjectTask> listProjectTasks(Long projectId);

    Long createTask(TaskSaveDTO dto);

    boolean updateTask(TaskSaveDTO dto);

    boolean deleteTasks(Long[] ids);

    /** 任务状态推进 START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/CANCEL */
    boolean action(Long id, TaskActionDTO dto);

    Long addDependency(TaskDependencyDTO dto);

    boolean removeDependency(Long id);

    List<ProjectTaskDependency> listDependencies(Long projectId);

    /** 成员个人责任状态推进：COMPLETED 完成 / WITHDRAWN 退出 */
    boolean updateMemberStatus(Long taskId, Long memberId, String memberStatus, String remark);
}
