
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowInfo
implements Serializable {
    private FormData formData;
    private FlowRequest flowRequest;

    public FormData getFormData() {
        return this.formData;
    }

    public void setFormData(FormData formData) {
        this.formData = formData;
    }

    public FlowRequest getFlowRequest() {
        return this.flowRequest;
    }

    public void setFlowRequest(FlowRequest flowRequest) {
        this.flowRequest = flowRequest;
    }
}

