package com.bory.pm.domain.dto;

/**
 * 任务依赖新增请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskDependencyDTO
{
    private Long projectId;
    private Long predecessorTaskId;
    private Long successorTaskId;
    /** FS/SS/FF/SF */
    private String dependencyType;
    private Integer lagDays;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPredecessorTaskId() { return predecessorTaskId; }
    public void setPredecessorTaskId(Long predecessorTaskId) { this.predecessorTaskId = predecessorTaskId; }
    public Long getSuccessorTaskId() { return successorTaskId; }
    public void setSuccessorTaskId(Long successorTaskId) { this.successorTaskId = successorTaskId; }
    public String getDependencyType() { return dependencyType; }
    public void setDependencyType(String dependencyType) { this.dependencyType = dependencyType; }
    public Integer getLagDays() { return lagDays; }
    public void setLagDays(Integer lagDays) { this.lagDays = lagDays; }
}
