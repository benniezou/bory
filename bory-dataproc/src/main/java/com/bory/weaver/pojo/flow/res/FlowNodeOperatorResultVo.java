
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.NodeOperator;

import java.util.List;

public class FlowNodeOperatorResultVo
extends MessageResult {
    private List<NodeOperator> data;

    public List<NodeOperator> getData() {
        return this.data;
    }

    public void setData(List<NodeOperator> data) {
        this.data = data;
    }
}

