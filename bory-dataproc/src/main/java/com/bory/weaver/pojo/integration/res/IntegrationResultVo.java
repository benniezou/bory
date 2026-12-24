
package com.bory.weaver.pojo.integration.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.integration.res.vo.IntegrationVo;

public class IntegrationResultVo
extends MessageResult {
    private IntegrationVo data;

    public IntegrationVo getData() {
        return this.data;
    }

    public void setData(IntegrationVo data) {
        this.data = data;
    }
}

