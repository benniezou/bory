
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowTime
implements Serializable {
    private String startTime;
    private String endTime;

    public FlowTime() {
    }

    public FlowTime(String startTime, String endTime) {
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return this.endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }
}

