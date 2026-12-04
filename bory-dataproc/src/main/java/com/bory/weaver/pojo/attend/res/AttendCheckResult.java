
package com.bory.weaver.pojo.attend.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.attend.res.vo.CheckVO;

public class AttendCheckResult
extends MessageResult {
    private CheckVO data;

    public CheckVO getData() {
        return this.data;
    }

    public void setData(CheckVO data) {
        this.data = data;
    }
}

