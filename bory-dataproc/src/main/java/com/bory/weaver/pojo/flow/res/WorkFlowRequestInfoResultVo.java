
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.WorkFlowRequestInfo;

public class WorkFlowRequestInfoResultVo
extends MessageResult {
    private WorkFlowRequestInfo data;

    public WorkFlowRequestInfo getData() {
        return this.data;
    }

    public void setData(WorkFlowRequestInfo data) {
        this.data = data;
    }
}

