
package com.bory.weaver.pojo.flow.res.vo;

import com.bory.weaver.pojo.MessageResult;

public class WorkFlowRequestStatus
extends MessageResult {
    private String creatertype;
    private WorkflowBaseInfo workflowBaseInfo;
    private String currentNodeType;
    private Long creatorId;
    private Long currentNode;
    private String errMsg;
    private Integer isremark;
    private String status;

    public Long getCurrentNode() {
        return this.currentNode;
    }

    public void setCurrentNode(Long currentNode) {
        this.currentNode = currentNode;
    }

    public String getCreatertype() {
        return this.creatertype;
    }

    public void setCreatertype(String creatertype) {
        this.creatertype = creatertype;
    }

    public WorkflowBaseInfo getWorkflowBaseInfo() {
        return this.workflowBaseInfo;
    }

    public void setWorkflowBaseInfo(WorkflowBaseInfo workflowBaseInfo) {
        this.workflowBaseInfo = workflowBaseInfo;
    }

    public String getCurrentNodeType() {
        return this.currentNodeType;
    }

    public void setCurrentNodeType(String currentNodeType) {
        this.currentNodeType = currentNodeType;
    }

    public Long getCreatorId() {
        return this.creatorId;
    }

    public void setCreatorId(Long creatorId) {
        this.creatorId = creatorId;
    }

    public String getErrMsg() {
        return this.errMsg;
    }

    public void setErrMsg(String errMsg) {
        this.errMsg = errMsg;
    }

    public Integer getIsremark() {
        return this.isremark;
    }

    public void setIsremark(Integer isremark) {
        this.isremark = isremark;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

