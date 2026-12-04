
package com.bory.weaver.pojo.flow.res.vo;

import com.bory.weaver.pojo.MessageResult;

public class FlowBasicInfoResultVo
extends MessageResult {
    private FlowBasicInfo data;

    public FlowBasicInfo getData() {
        return this.data;
    }

    public void setData(FlowBasicInfo data) {
        this.data = data;
    }
}

