
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowRequest
implements Serializable {
    private FlowCreator creator;
    private boolean delete;
    private String finishTime;
    private Long flowSequence;
    private Long formData;
    private Long formId;
    private Long id;
    private String name;
    private String requestTime;
    private String statusType;
    private String serNum;

    public String getSerNum() {
        return this.serNum;
    }

    public void setSerNum(String serNum) {
        this.serNum = serNum;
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

    public String getFinishTime() {
        return this.finishTime;
    }

    public void setFinishTime(String finishTime) {
        this.finishTime = finishTime;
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

