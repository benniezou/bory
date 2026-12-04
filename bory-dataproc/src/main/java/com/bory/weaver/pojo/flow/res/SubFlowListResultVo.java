
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.SubFlow;

import java.util.List;

public class SubFlowListResultVo
extends MessageResult {
    private List<SubFlow> data;

    public List<SubFlow> getData() {
        return this.data;
    }

    public void setData(List<SubFlow> data) {
        this.data = data;
    }
}

