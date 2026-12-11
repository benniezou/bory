package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 任务依赖新增请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskDependencyDTO
{
    private Long projectId;
    @NotNull(message = "前置任务与后置任务不能为空")
    private Long predecessorTaskId;
    @NotNull(message = "前置任务与后置任务不能为空")
    private Long successorTaskId;
    /** FS/SS/FF/SF */
    @Pattern(regexp = "FS|SS|FF|SF", message = "依赖类型仅支持 FS/SS/FF/SF")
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
