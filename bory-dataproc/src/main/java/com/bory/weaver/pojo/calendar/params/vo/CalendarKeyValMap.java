
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;
import java.util.List;

public class CalendarKeyValMap
implements Serializable {
    private String name;
    private Long manager;
    private String startDate;
    private String endDate;
    private Long calendarType;
    private String priority;
    private String secret;
    private boolean allDay;
    private String receiptSwitch;
    private String signType;
    private String placeType;
    private String placeSetting;
    private String repeatSetting;
    private String entityRemind;
    private String calendarStatus;
    private String roomId;
    private List<PermissionEntry> permissionEntry;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getManager() {
        return this.manager;
    }

    public void setManager(Long manager) {
        this.manager = manager;
    }

    public String getStartDate() {
        return this.startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public Long getCalendarType() {
        return this.calendarType;
    }

    public void setCalendarType(Long calendarType) {
        this.calendarType = calendarType;
    }

    public String getPriority() {
        return this.priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getSecret() {
        return this.secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public boolean isAllDay() {
        return this.allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }

    public String getReceiptSwitch() {
        return this.receiptSwitch;
    }

    public void setReceiptSwitch(String receiptSwitch) {
        this.receiptSwitch = receiptSwitch;
    }

    public String getSignType() {
        return this.signType;
    }

    public void setSignType(String signType) {
        this.signType = signType;
    }

    public String getPlaceType() {
        return this.placeType;
    }

    public void setPlaceType(String placeType) {
        this.placeType = placeType;
    }

    public String getPlaceSetting() {
        return this.placeSetting;
    }

    public void setPlaceSetting(String placeSetting) {
        this.placeSetting = placeSetting;
    }

    public String getRepeatSetting() {
        return this.repeatSetting;
    }

    public void setRepeatSetting(String repeatSetting) {
        this.repeatSetting = repeatSetting;
    }

    public String getEntityRemind() {
        return this.entityRemind;
    }

    public void setEntityRemind(String entityRemind) {
        this.entityRemind = entityRemind;
    }

    public String getCalendarStatus() {
        return this.calendarStatus;
    }

    public void setCalendarStatus(String calendarStatus) {
        this.calendarStatus = calendarStatus;
    }

    public String getRoomId() {
        return this.roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public List<PermissionEntry> getPermissionEntry() {
        return this.permissionEntry;
    }

    public void setPermissionEntry(List<PermissionEntry> permissionEntry) {
        this.permissionEntry = permissionEntry;
    }
}

