package com.bory.gad.resource.usage.dto;

/**
 * 办公资源异常分配请求。
 */
public class ResourceExceptionAssignRequest {

    private Long assignedTo;

    public Long getAssignedTo() {
        return assignedTo;
    }

    public void setAssignedTo(Long assignedTo) {
        this.assignedTo = assignedTo;
    }
}
