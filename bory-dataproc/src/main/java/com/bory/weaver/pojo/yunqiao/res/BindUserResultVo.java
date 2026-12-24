
package com.bory.weaver.pojo.yunqiao.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.yunqiao.res.vo.OaUserData;

public class BindUserResultVo
extends MessageResult {
    private OaUserData data;

    public OaUserData getData() {
        return this.data;
    }

    public void setData(OaUserData data) {
        this.data = data;
    }
}

