
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.flow.res.vo.FlowMessage;

import java.io.Serializable;

public class FlowRequestResultVo
implements Serializable {
    private FlowMessage message;

    public FlowMessage getMessage() {
        return this.message;
    }

    public void setMessage(FlowMessage message) {
        this.message = message;
    }
}

