
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class AbsenceDay
implements Serializable {
    private String day;
    private String date;

    public String getDay() {
        return this.day;
    }

    public void setDay(String day) {
        this.day = day;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}

