
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class EarlyOut
implements Serializable {
    private String signTime;
    private Integer mins;
    private String period;
    private String date;

    public String getSignTime() {
        return this.signTime;
    }

    public void setSignTime(String signTime) {
        this.signTime = signTime;
    }

    public Integer getMins() {
        return this.mins;
    }

    public void setMins(Integer mins) {
        this.mins = mins;
    }

    public String getPeriod() {
        return this.period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}

