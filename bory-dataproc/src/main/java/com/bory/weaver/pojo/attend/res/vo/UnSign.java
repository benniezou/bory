
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class UnSign
implements Serializable {
    private String type;
    private String period;
    private String date;

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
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

