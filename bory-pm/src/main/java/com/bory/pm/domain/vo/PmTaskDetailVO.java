package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.PmProjectTaskDependency;
import com.bory.pm.domain.PmProjectTaskLog;
import com.bory.pm.domain.PmProjectTaskMember;
import java.util.List;

/**
 * 任务详情（含成员、依赖、履历）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskDetailVO
{
    private PmProjectTask task;
    private List<PmProjectTaskMember> members;
    private List<PmProjectTaskDependency> dependencies;
    private List<PmProjectTaskLog> logs;

    public PmProjectTask getTask() { return task; }
    public void setTask(PmProjectTask task) { this.task = task; }
    public List<PmProjectTaskMember> getMembers() { return members; }
    public void setMembers(List<PmProjectTaskMember> members) { this.members = members; }
    public List<PmProjectTaskDependency> getDependencies() { return dependencies; }
    public void setDependencies(List<PmProjectTaskDependency> dependencies) { this.dependencies = dependencies; }
    public List<PmProjectTaskLog> getLogs() { return logs; }
    public void setLogs(List<PmProjectTaskLog> logs) { this.logs = logs; }
}
