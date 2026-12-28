
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowFrom
implements Serializable {
    private Long id;
    private String name;
    private Long workflowId;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(Long workflowId) {
        this.workflowId = workflowId;
    }
}

