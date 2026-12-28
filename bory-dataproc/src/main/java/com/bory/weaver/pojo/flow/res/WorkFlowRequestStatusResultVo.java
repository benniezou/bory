
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.WorkFlowRequestStatus;

public class WorkFlowRequestStatusResultVo
extends MessageResult {
    private WorkFlowRequestStatus data;

    public WorkFlowRequestStatus getData() {
        return this.data;
    }

    public void setData(WorkFlowRequestStatus data) {
        this.data = data;
    }
}

