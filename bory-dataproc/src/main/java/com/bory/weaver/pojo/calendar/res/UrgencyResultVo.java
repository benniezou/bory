
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.Urgency;

import java.util.List;

public class UrgencyResultVo
extends MessageResult {
    private List<Urgency> data;

    public List<Urgency> getData() {
        return this.data;
    }

    public void setData(List<Urgency> data) {
        this.data = data;
    }
}

