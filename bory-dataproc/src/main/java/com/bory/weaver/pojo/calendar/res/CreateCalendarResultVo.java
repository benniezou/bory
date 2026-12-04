
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.CreateCalendarVo;

public class CreateCalendarResultVo
extends MessageResult {
    private CreateCalendarVo data;

    public CreateCalendarVo getData() {
        return this.data;
    }

    public void setData(CreateCalendarVo data) {
        this.data = data;
    }
}

