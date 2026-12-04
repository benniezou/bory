
package com.bory.weaver.pojo.calendar.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.res.vo.CalendarType;

import java.util.List;

public class TypeResultVo
extends MessageResult {
    private List<CalendarType> data;

    public List<CalendarType> getData() {
        return this.data;
    }

    public void setData(List<CalendarType> data) {
        this.data = data;
    }
}

