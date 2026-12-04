
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class PlanWorkTime
implements Serializable {
    private String date;
    private String period;
    private String total;
    private String nextDay;

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getPeriod() {
        return this.period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getTotal() {
        return this.total;
    }

    public void setTotal(String total) {
        this.total = total;
    }

    public String getNextDay() {
        return this.nextDay;
    }

    public void setNextDay(String nextDay) {
        this.nextDay = nextDay;
    }
}

