
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class WorkFlowRequestInfo
implements Serializable {
    private WorkflowBaseInfo workflowBaseInfo;
    private List<WorkFlowRequestLog> workflowRequestLogs;
    private WorkFlowRequestFromData formData;
    private String status;

    public WorkflowBaseInfo getWorkflowBaseInfo() {
        return this.workflowBaseInfo;
    }

    public void setWorkflowBaseInfo(WorkflowBaseInfo workflowBaseInfo) {
        this.workflowBaseInfo = workflowBaseInfo;
    }

    public List<WorkFlowRequestLog> getWorkflowRequestLogs() {
        return this.workflowRequestLogs;
    }

    public void setWorkflowRequestLogs(List<WorkFlowRequestLog> workflowRequestLogs) {
        this.workflowRequestLogs = workflowRequestLogs;
    }

    public WorkFlowRequestFromData getFormData() {
        return this.formData;
    }

    public void setFormData(WorkFlowRequestFromData formData) {
        this.formData = formData;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

