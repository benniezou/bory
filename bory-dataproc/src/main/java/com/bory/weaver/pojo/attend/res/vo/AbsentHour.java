
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class AbsentHour
implements Serializable {
    private String mins;
    private String hour;
    private String date;

    public String getMins() {
        return this.mins;
    }

    public void setMins(String mins) {
        this.mins = mins;
    }

    public String getHour() {
        return this.hour;
    }

    public void setHour(String hour) {
        this.hour = hour;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}

