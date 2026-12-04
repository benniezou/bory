
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowList;

import java.util.List;

public class FlowListResultVo
extends MessageResult {
    private List<FlowList> data;

    public List<FlowList> getData() {
        return this.data;
    }

    public void setData(List<FlowList> data) {
        this.data = data;
    }
}

