
package com.bory.weaver.pojo.room.params;

import java.io.Serializable;

public class RoomVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private String name;
    private String place;
    private Integer galleryful;
    private boolean projector;
    private String remarks;
    private boolean locked;
    private Long id;
    private String propertyName;
    private String propertyValue;
    private String start;
    private String end;
    private Long creator;
    private String beginDatetime;
    private String endDatetime;
    private Long caller;
    private Long contacter;
    private String mtDesc;
    private String hrmMembers;
    private String address;
    private String customizeAddress;
    private String orgMembers;
    private String remindType;
    private Integer remindImmediately;
    private Integer remindBeforeStart;
    private Integer remindBeforeEnd;
    private Integer remindHoursBeforeStart;
    private Integer remindTimesBeforeStart;
    private Integer remindHoursBeforeEnd;
    private Integer remindTimesBeforeEnd;
    private Long selectUser;
    private String current;
    private String pageSize;
    private Integer mtStatus;
    private String beginDate;
    private String endDate;
    private Long mtId;

    public Long getMtId() {
        return this.mtId;
    }

    public void setMtId(Long mtId) {
        this.mtId = mtId;
    }

    public Integer getMtStatus() {
        return this.mtStatus;
    }

    public void setMtStatus(Integer mtStatus) {
        this.mtStatus = mtStatus;
    }

    public String getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(String beginDate) {
        this.beginDate = beginDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public Long getSelectUser() {
        return this.selectUser;
    }

    public void setSelectUser(Long selectUser) {
        this.selectUser = selectUser;
    }

    public String getCurrent() {
        return this.current;
    }

    public void setCurrent(String current) {
        this.current = current;
    }

    public String getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public String getBeginDatetime() {
        return this.beginDatetime;
    }

    public void setBeginDatetime(String beginDatetime) {
        this.beginDatetime = beginDatetime;
    }

    public String getEndDatetime() {
        return this.endDatetime;
    }

    public void setEndDatetime(String endDatetime) {
        this.endDatetime = endDatetime;
    }

    public Long getCaller() {
        return this.caller;
    }

    public void setCaller(Long caller) {
        this.caller = caller;
    }

    public Long getContacter() {
        return this.contacter;
    }

    public void setContacter(Long contacter) {
        this.contacter = contacter;
    }

    public String getMtDesc() {
        return this.mtDesc;
    }

    public void setMtDesc(String mtDesc) {
        this.mtDesc = mtDesc;
    }

    public String getHrmMembers() {
        return this.hrmMembers;
    }

    public void setHrmMembers(String hrmMembers) {
        this.hrmMembers = hrmMembers;
    }

    public String getAddress() {
        return this.address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCustomizeAddress() {
        return this.customizeAddress;
    }

    public void setCustomizeAddress(String customizeAddress) {
        this.customizeAddress = customizeAddress;
    }

    public String getOrgMembers() {
        return this.orgMembers;
    }

    public void setOrgMembers(String orgMembers) {
        this.orgMembers = orgMembers;
    }

    public String getRemindType() {
        return this.remindType;
    }

    public void setRemindType(String remindType) {
        this.remindType = remindType;
    }

    public Integer getRemindImmediately() {
        return this.remindImmediately;
    }

    public void setRemindImmediately(Integer remindImmediately) {
        this.remindImmediately = remindImmediately;
    }

    public Integer getRemindBeforeStart() {
        return this.remindBeforeStart;
    }

    public void setRemindBeforeStart(Integer remindBeforeStart) {
        this.remindBeforeStart = remindBeforeStart;
    }

    public Integer getRemindBeforeEnd() {
        return this.remindBeforeEnd;
    }

    public void setRemindBeforeEnd(Integer remindBeforeEnd) {
        this.remindBeforeEnd = remindBeforeEnd;
    }

    public Integer getRemindHoursBeforeStart() {
        return this.remindHoursBeforeStart;
    }

    public void setRemindHoursBeforeStart(Integer remindHoursBeforeStart) {
        this.remindHoursBeforeStart = remindHoursBeforeStart;
    }

    public Integer getRemindTimesBeforeStart() {
        return this.remindTimesBeforeStart;
    }

    public void setRemindTimesBeforeStart(Integer remindTimesBeforeStart) {
        this.remindTimesBeforeStart = remindTimesBeforeStart;
    }

    public Integer getRemindHoursBeforeEnd() {
        return this.remindHoursBeforeEnd;
    }

    public void setRemindHoursBeforeEnd(Integer remindHoursBeforeEnd) {
        this.remindHoursBeforeEnd = remindHoursBeforeEnd;
    }

    public Integer getRemindTimesBeforeEnd() {
        return this.remindTimesBeforeEnd;
    }

    public void setRemindTimesBeforeEnd(Integer remindTimesBeforeEnd) {
        this.remindTimesBeforeEnd = remindTimesBeforeEnd;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPlace() {
        return this.place;
    }

    public void setPlace(String place) {
        this.place = place;
    }

    public Integer getGalleryful() {
        return this.galleryful;
    }

    public void setGalleryful(Integer galleryful) {
        this.galleryful = galleryful;
    }

    public boolean isProjector() {
        return this.projector;
    }

    public void setProjector(boolean projector) {
        this.projector = projector;
    }

    public String getRemarks() {
        return this.remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPropertyName() {
        return this.propertyName;
    }

    public void setPropertyName(String propertyName) {
        this.propertyName = propertyName;
    }

    public String getPropertyValue() {
        return this.propertyValue;
    }

    public void setPropertyValue(String propertyValue) {
        this.propertyValue = propertyValue;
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
}

