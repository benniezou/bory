
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.AgentResult;

public class AgentResultVo
extends MessageResult {
    private AgentResult data;

    public AgentResult getData() {
        return this.data;
    }

    public void setData(AgentResult data) {
        this.data = data;
    }
}

