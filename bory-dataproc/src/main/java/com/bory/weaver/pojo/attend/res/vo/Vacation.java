
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class Vacation
implements Serializable {
    private String name;
    private Integer hour;
    private String vacationId;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getHour() {
        return this.hour;
    }

    public void setHour(Integer hour) {
        this.hour = hour;
    }

    public String getVacationId() {
        return this.vacationId;
    }

    public void setVacationId(String vacationId) {
        this.vacationId = vacationId;
    }
}

