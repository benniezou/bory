
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class AgentResult
implements Serializable {
    private Long agentId;
    private List<WorkflowBaseInfo> workflowInfo;

    public Long getAgentId() {
        return this.agentId;
    }

    public void setAgentId(Long agentId) {
        this.agentId = agentId;
    }

    public List<WorkflowBaseInfo> getWorkflowInfo() {
        return this.workflowInfo;
    }

    public void setWorkflowInfo(List<WorkflowBaseInfo> workflowInfo) {
        this.workflowInfo = workflowInfo;
    }
}

