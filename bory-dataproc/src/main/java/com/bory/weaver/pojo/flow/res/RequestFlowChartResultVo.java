
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.RequestFlowChart;

public class RequestFlowChartResultVo
extends MessageResult {
    private RequestFlowChart data;

    public RequestFlowChart getData() {
        return this.data;
    }

    public void setData(RequestFlowChart data) {
        this.data = data;
    }
}

