
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.AgendaData;

import java.util.List;

public class AgendaResultVo
extends MessageResult {
    private List<AgendaData> data;

    public List<AgendaData> getData() {
        return this.data;
    }

    public void setData(List<AgendaData> data) {
        this.data = data;
    }
}

