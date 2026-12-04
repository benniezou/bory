
package com.bory.weaver.pojo.flow.res.vo;

import com.bory.weaver.pojo.NormalResult;

public class FlowMessage
extends NormalResult {
    private String requestId;

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }
}

