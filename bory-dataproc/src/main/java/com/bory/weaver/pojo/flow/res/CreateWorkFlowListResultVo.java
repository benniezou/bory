
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.CreateWorkFlow;

import java.util.List;

public class CreateWorkFlowListResultVo
extends MessageResult {
    private List<CreateWorkFlow> data;

    public List<CreateWorkFlow> getData() {
        return this.data;
    }

    public void setData(List<CreateWorkFlow> data) {
        this.data = data;
    }
}

