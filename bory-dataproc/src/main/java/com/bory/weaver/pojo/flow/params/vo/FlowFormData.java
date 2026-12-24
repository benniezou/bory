
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;
import java.util.List;

public class FlowFormData
implements Serializable {
    private Long formId;
    private List<FlowDataDetail> dataDetails;
    private String module;

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public List<FlowDataDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<FlowDataDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }
}

