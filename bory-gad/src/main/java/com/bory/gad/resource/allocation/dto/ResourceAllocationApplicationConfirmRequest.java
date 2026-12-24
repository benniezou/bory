package com.bory.gad.resource.allocation.dto;

import java.util.List;

/** 办公资源分配申请交付确认请求。 */
public class ResourceAllocationApplicationConfirmRequest {

    /** 多部门共享（MULTI_DEPARTMENT）确认时必填的目标部门列表 */
    private List<Long> targetDeptIds;

    public List<Long> getTargetDeptIds() { return targetDeptIds; }
    public void setTargetDeptIds(List<Long> targetDeptIds) { this.targetDeptIds = targetDeptIds; }
}
