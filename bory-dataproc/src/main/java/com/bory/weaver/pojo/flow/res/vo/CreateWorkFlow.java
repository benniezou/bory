
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class CreateWorkFlow
implements Serializable {
    private String id;
    private String workflowName;
    private String workflowDesc;
    private String creatorName;
    private String workflowType;
    private String tenantKey;
    private String belongType;
    private Double orderId;
    private String versionId;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getWorkflowName() {
        return this.workflowName;
    }

    public void setWorkflowName(String workflowName) {
        this.workflowName = workflowName;
    }

    public String getWorkflowDesc() {
        return this.workflowDesc;
    }

    public void setWorkflowDesc(String workflowDesc) {
        this.workflowDesc = workflowDesc;
    }

    public String getCreatorName() {
        return this.creatorName;
    }

    public void setCreatorName(String creatorName) {
        this.creatorName = creatorName;
    }

    public String getWorkflowType() {
        return this.workflowType;
    }

    public void setWorkflowType(String workflowType) {
        this.workflowType = workflowType;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getBelongType() {
        return this.belongType;
    }

    public void setBelongType(String belongType) {
        this.belongType = belongType;
    }

    public Double getOrderId() {
        return this.orderId;
    }

    public void setOrderId(Double orderId) {
        this.orderId = orderId;
    }

    public String getVersionId() {
        return this.versionId;
    }

    public void setVersionId(String versionId) {
        this.versionId = versionId;
    }
}

