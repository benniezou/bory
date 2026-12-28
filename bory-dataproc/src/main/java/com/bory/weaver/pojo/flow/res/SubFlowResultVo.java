
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.SubFlow;

public class SubFlowResultVo
extends MessageResult {
    private SubFlow data;

    public SubFlow getData() {
        return this.data;
    }

    public void setData(SubFlow data) {
        this.data = data;
    }
}

