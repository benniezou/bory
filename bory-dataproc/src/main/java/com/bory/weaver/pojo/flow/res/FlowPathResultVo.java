
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowPath;

import java.util.List;

public class FlowPathResultVo
extends MessageResult {
    private List<FlowPath> data;

    public List<FlowPath> getData() {
        return this.data;
    }

    public void setData(List<FlowPath> data) {
        this.data = data;
    }
}

