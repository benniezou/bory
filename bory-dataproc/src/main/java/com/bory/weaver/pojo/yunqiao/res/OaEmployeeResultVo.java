
package com.bory.weaver.pojo.yunqiao.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.yunqiao.res.vo.OaEmployeeData;

public class OaEmployeeResultVo
extends MessageResult {
    private OaEmployeeData data;

    public OaEmployeeData getData() {
        return this.data;
    }

    public void setData(OaEmployeeData data) {
        this.data = data;
    }
}

