
package com.bory.weaver.pojo.calendar.res.vo;

import java.io.Serializable;

public class AgendaData
implements Serializable {
    private boolean allDay;
    private Creator creator;
    private Creator manager;
    private boolean watched;
    private String start;
    private String end;
    private CalendarTypeEntity calendarTypeEntity;
    private String id;
    private Integer repeatNum;
    private String title;
    private String status;

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Creator getManager() {
        return this.manager;
    }

    public void setManager(Creator manager) {
        this.manager = manager;
    }

    public boolean isAllDay() {
        return this.allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }

    public Creator getCreator() {
        return this.creator;
    }

    public void setCreator(Creator creator) {
        this.creator = creator;
    }

    public boolean isWatched() {
        return this.watched;
    }

    public void setWatched(boolean watched) {
        this.watched = watched;
    }

    public String getStart() {
        return this.start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return this.end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    public CalendarTypeEntity getCalendarTypeEntity() {
        return this.calendarTypeEntity;
    }

    public void setCalendarTypeEntity(CalendarTypeEntity calendarTypeEntity) {
        this.calendarTypeEntity = calendarTypeEntity;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Integer getRepeatNum() {
        return this.repeatNum;
    }

    public void setRepeatNum(Integer repeatNum) {
        this.repeatNum = repeatNum;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}

