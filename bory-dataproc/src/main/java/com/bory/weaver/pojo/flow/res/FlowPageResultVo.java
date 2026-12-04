
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowPageResult;

public class FlowPageResultVo
extends MessageResult {
    private FlowPageResult data;

    public FlowPageResult getData() {
        return this.data;
    }

    public void setData(FlowPageResult data) {
        this.data = data;
    }
}

