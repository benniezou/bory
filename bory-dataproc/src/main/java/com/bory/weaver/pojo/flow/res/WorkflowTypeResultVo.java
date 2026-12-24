
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowType;

import java.util.List;

public class WorkflowTypeResultVo
extends MessageResult {
    private List<FlowType> data;

    public List<FlowType> getData() {
        return this.data;
    }

    public void setData(List<FlowType> data) {
        this.data = data;
    }
}

