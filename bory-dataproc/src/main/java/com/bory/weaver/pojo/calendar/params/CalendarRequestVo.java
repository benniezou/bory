
package com.bory.weaver.pojo.calendar.params;

import com.bory.weaver.pojo.calendar.params.vo.*;

import java.io.Serializable;
import java.util.List;

public class CalendarRequestVo
implements Serializable {
    private String accessToken;
    private String employeeIds;
    private String deptIds;
    private Long start;
    private Long end;
    private CalendarSimpleEmployee simpleEmployee;
    private String name;
    private Long creator;
    private Long manager;
    private String startDate;
    private String endDate;
    private String content;
    private Long calendarType;
    private String priority;
    private String secret;
    private boolean allDay;
    private String receiptSwitch;
    private String signType;
    private PlaceType placeType;
    private List<PermissionEntry> permissionEntry;
    private CalendarSignConfig signConfig;
    private Long id;
    private Long userId;
    private String tenantKey;
    private String beginDate;
    private String calendarStatus;
    private Integer page;
    private Integer pageSize;
    private String propertyName;
    private Object propertyValue;
    private CalendarKeyValMap keyValMap;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getEmployeeIds() {
        return this.employeeIds;
    }

    public void setEmployeeIds(String employeeIds) {
        this.employeeIds = employeeIds;
    }

    public String getDeptIds() {
        return this.deptIds;
    }

    public void setDeptIds(String deptIds) {
        this.deptIds = deptIds;
    }

    public Long getStart() {
        return this.start;
    }

    public void setStart(Long start) {
        this.start = start;
    }

    public Long getEnd() {
        return this.end;
    }

    public void setEnd(Long end) {
        this.end = end;
    }

    public CalendarSimpleEmployee getSimpleEmployee() {
        return this.simpleEmployee;
    }

    public void setSimpleEmployee(CalendarSimpleEmployee simpleEmployee) {
        this.simpleEmployee = simpleEmployee;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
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

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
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

    public PlaceType getPlaceType() {
        return this.placeType;
    }

    public void setPlaceType(PlaceType placeType) {
        this.placeType = placeType;
    }

    public List<PermissionEntry> getPermissionEntry() {
        return this.permissionEntry;
    }

    public void setPermissionEntry(List<PermissionEntry> permissionEntry) {
        this.permissionEntry = permissionEntry;
    }

    public CalendarSignConfig getSignConfig() {
        return this.signConfig;
    }

    public void setSignConfig(CalendarSignConfig signConfig) {
        this.signConfig = signConfig;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(String beginDate) {
        this.beginDate = beginDate;
    }

    public String getCalendarStatus() {
        return this.calendarStatus;
    }

    public void setCalendarStatus(String calendarStatus) {
        this.calendarStatus = calendarStatus;
    }

    public Integer getPage() {
        return this.page;
    }

    public void setPage(Integer page) {
        this.page = page;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public String getPropertyName() {
        return this.propertyName;
    }

    public void setPropertyName(String propertyName) {
        this.propertyName = propertyName;
    }

    public Object getPropertyValue() {
        return this.propertyValue;
    }

    public void setPropertyValue(Object propertyValue) {
        this.propertyValue = propertyValue;
    }

    public CalendarKeyValMap getKeyValMap() {
        return this.keyValMap;
    }

    public void setKeyValMap(CalendarKeyValMap keyValMap) {
        this.keyValMap = keyValMap;
    }
}

