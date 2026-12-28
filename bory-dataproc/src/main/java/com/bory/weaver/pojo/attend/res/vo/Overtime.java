
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class Overtime
implements Serializable {
    private boolean isLieuLeave;
    private String timeLength;
    private String start;
    private String dayType;
    private String end;

    public boolean isLieuLeave() {
        return this.isLieuLeave;
    }

    public void setLieuLeave(boolean lieuLeave) {
        this.isLieuLeave = lieuLeave;
    }

    public String getTimeLength() {
        return this.timeLength;
    }

    public void setTimeLength(String timeLength) {
        this.timeLength = timeLength;
    }

    public String getStart() {
        return this.start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getDayType() {
        return this.dayType;
    }

    public void setDayType(String dayType) {
        this.dayType = dayType;
    }

    public String getEnd() {
        return this.end;
    }

    public void setEnd(String end) {
        this.end = end;
    }
}

