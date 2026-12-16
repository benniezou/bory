package com.bory.pm.domain.vo;

import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectTaskDependency;
import com.bory.pm.domain.ProjectTaskLog;
import com.bory.pm.domain.ProjectTaskMember;
import java.util.List;

/**
 * 任务详情（含成员、依赖、履历）
 *
 * @author bory
 * @date 2026-12-08
 */
public class TaskDetailVO
{
    private ProjectTask task;
    private List<ProjectTaskMember> members;
    private List<ProjectTaskDependency> dependencies;
    private List<ProjectTaskLog> logs;

    public ProjectTask getTask() { return task; }
    public void setTask(ProjectTask task) { this.task = task; }
    public List<ProjectTaskMember> getMembers() { return members; }
    public void setMembers(List<ProjectTaskMember> members) { this.members = members; }
    public List<ProjectTaskDependency> getDependencies() { return dependencies; }
    public void setDependencies(List<ProjectTaskDependency> dependencies) { this.dependencies = dependencies; }
    public List<ProjectTaskLog> getLogs() { return logs; }
    public void setLogs(List<ProjectTaskLog> logs) { this.logs = logs; }
}
