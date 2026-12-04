
package com.bory.weaver.pojo.yunqiao.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.yunqiao.res.vo.HrmUserOA;

public class BindUserResultVo
extends MessageResult {
    private HrmUserOA data;

    public HrmUserOA getData() {
        return this.data;
    }

    public void setData(HrmUserOA data) {
        this.data = data;
    }
}

