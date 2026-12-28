
package com.bory.weaver.pojo.room.res;

import com.bory.weaver.pojo.room.res.vo.MeetingData;

import java.io.Serializable;
import java.util.List;

public class MeetingResultVo
implements Serializable {
    private List<MeetingData> data;

    public List<MeetingData> getData() {
        return this.data;
    }

    public void setData(List<MeetingData> data) {
        this.data = data;
    }
}

