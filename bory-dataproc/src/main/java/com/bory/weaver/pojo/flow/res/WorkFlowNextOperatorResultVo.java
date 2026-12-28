
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.WorkFlowRequestNextOperator;

import java.util.List;

public class WorkFlowNextOperatorResultVo
extends MessageResult {
    private List<WorkFlowRequestNextOperator> data;

    public List<WorkFlowRequestNextOperator> getData() {
        return this.data;
    }

    public void setData(List<WorkFlowRequestNextOperator> data) {
        this.data = data;
    }
}

