
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.AgendaQueryData;

public class AgendaQueryResultVo
extends MessageResult {
    private AgendaQueryData data;

    public AgendaQueryData getData() {
        return this.data;
    }

    public void setData(AgendaQueryData data) {
        this.data = data;
    }
}

