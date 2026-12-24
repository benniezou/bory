
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.AddShareResult;

import java.util.List;

public class AddShareResultVo
extends MessageResult {
    private List<AddShareResult> data;

    public List<AddShareResult> getData() {
        return this.data;
    }

    public void setData(List<AddShareResult> data) {
        this.data = data;
    }
}

