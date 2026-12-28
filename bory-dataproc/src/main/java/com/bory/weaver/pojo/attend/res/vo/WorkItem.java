
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class WorkItem
implements Serializable {
    private String time;
    private String date;

    public String getTime() {
        return this.time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}

