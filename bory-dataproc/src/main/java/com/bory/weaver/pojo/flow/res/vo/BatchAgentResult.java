
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class BatchAgentResult
implements Serializable {
    private AgentMessage message;

    public AgentMessage getMessage() {
        return this.message;
    }

    public void setMessage(AgentMessage message) {
        this.message = message;
    }
}

