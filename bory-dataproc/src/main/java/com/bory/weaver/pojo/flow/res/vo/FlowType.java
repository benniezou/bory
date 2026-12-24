
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowType
implements Serializable {
    private String workflowTypeId;
    private String workflowTypeName;

    public String getWorkflowTypeId() {
        return this.workflowTypeId;
    }

    public void setWorkflowTypeId(String workflowTypeId) {
        this.workflowTypeId = workflowTypeId;
    }

    public String getWorkflowTypeName() {
        return this.workflowTypeName;
    }

    public void setWorkflowTypeName(String workflowTypeName) {
        this.workflowTypeName = workflowTypeName;
    }
}

