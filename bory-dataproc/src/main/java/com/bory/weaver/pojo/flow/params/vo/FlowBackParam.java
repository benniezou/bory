
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;

public class FlowBackParam
implements Serializable {
    private boolean batch;
    private String requestLogId;
    private String targetCId;
    private String targetUserId;

    public boolean isBatch() {
        return this.batch;
    }

    public void setBatch(boolean batch) {
        this.batch = batch;
    }

    public String getRequestLogId() {
        return this.requestLogId;
    }

    public void setRequestLogId(String requestLogId) {
        this.requestLogId = requestLogId;
    }

    public String getTargetCId() {
        return this.targetCId;
    }

    public void setTargetCId(String targetCId) {
        this.targetCId = targetCId;
    }

    public String getTargetUserId() {
        return this.targetUserId;
    }

    public void setTargetUserId(String targetUserId) {
        this.targetUserId = targetUserId;
    }
}

