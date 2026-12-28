
package com.bory.weaver.pojo.calendar.res.vo;

import java.io.Serializable;

public class CalendarTypeEntity
implements Serializable {
    private String color;
    private String name;
    private String id;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getColor() {
        return this.color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

