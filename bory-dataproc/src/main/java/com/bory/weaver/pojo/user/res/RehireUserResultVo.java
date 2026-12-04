
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.user.res.vo.RehireInfo;

import java.util.List;

public class RehireUserResultVo
extends MessageResult {
    private List<RehireInfo> data;

    public List<RehireInfo> getData() {
        return this.data;
    }

    public void setData(List<RehireInfo> data) {
        this.data = data;
    }
}

