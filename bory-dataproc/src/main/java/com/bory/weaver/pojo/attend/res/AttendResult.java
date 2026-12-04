
package com.bory.weaver.pojo.attend.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.attend.res.vo.AttendResultVo;

import java.util.List;

public class AttendResult
extends MessageResult {
    private List<AttendResultVo> data;

    public List<AttendResultVo> getData() {
        return this.data;
    }

    public void setData(List<AttendResultVo> data) {
        this.data = data;
    }
}

