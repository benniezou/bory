
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class FlowOperate
implements Serializable {
    private String id;
    private String name;
    private List<String> formIds;
    private String status;
    private FlowCreator creator;
    private boolean delete;
    private Long flowSequence;
    private Long formData;
    private Long formId;
    private String requestTime;
    private String statusType;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getFormIds() {
        return this.formIds;
    }

    public void setFormIds(List<String> formIds) {
        this.formIds = formIds;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public FlowCreator getCreator() {
        return this.creator;
    }

    public void setCreator(FlowCreator creator) {
        this.creator = creator;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public Long getFlowSequence() {
        return this.flowSequence;
    }

    public void setFlowSequence(Long flowSequence) {
        this.flowSequence = flowSequence;
    }

    public Long getFormData() {
        return this.formData;
    }

    public void setFormData(Long formData) {
        this.formData = formData;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public String getRequestTime() {
        return this.requestTime;
    }

    public void setRequestTime(String requestTime) {
        this.requestTime = requestTime;
    }

    public String getStatusType() {
        return this.statusType;
    }

    public void setStatusType(String statusType) {
        this.statusType = statusType;
    }
}

