
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowSign;

import java.util.List;

public class FlowSignResultVo
extends MessageResult {
    private List<FlowSign> data;

    public List<FlowSign> getData() {
        return this.data;
    }

    public void setData(List<FlowSign> data) {
        this.data = data;
    }
}

