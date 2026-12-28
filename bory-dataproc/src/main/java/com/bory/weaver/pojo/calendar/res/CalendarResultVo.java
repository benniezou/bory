
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.CalendarResultData;

public class CalendarResultVo
extends MessageResult {
    private CalendarResultData data;

    public CalendarResultData getData() {
        return this.data;
    }

    public void setData(CalendarResultData data) {
        this.data = data;
    }
}

