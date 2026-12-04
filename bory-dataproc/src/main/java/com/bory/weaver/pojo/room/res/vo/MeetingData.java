
package com.bory.weaver.pojo.room.res.vo;

import java.io.Serializable;
import java.util.List;

public class MeetingData
implements Serializable {
    private Long meetingId;
    private Long id;
    private String createTime;
    private String name;
    private List<RoomCreator> creator;
    private List<RoomCreator> caller;
    private List<RoomCreator> contacter;
    private String beginDatetime;
    private String endDatetime;
    private String customizeAddress;
    private List<MeetingAddress> address;
    private String mtDesc;
    private Integer mtStatus;
    private List<MeetingType> mtType;
    private List<String> orgMembers;
    private String remindType;
    private Integer remindImmediately;
    private Integer remindBeforeStart;
    private Integer remindBeforeEnd;
    private Integer remindHoursBeforeStart;
    private Integer remindTimesBeforeStart;
    private Integer remindHoursBeforeEnd;
    private Integer remindTimesBeforeEnd;
    private List<String> msg;

    public List<String> getMsg() {
        return this.msg;
    }

    public void setMsg(List<String> msg) {
        this.msg = msg;
    }

    public List<RoomCreator> getContacter() {
        return this.contacter;
    }

    public void setContacter(List<RoomCreator> contacter) {
        this.contacter = contacter;
    }

    public Long getMeetingId() {
        return this.meetingId;
    }

    public void setMeetingId(Long meetingId) {
        this.meetingId = meetingId;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<RoomCreator> getCreator() {
        return this.creator;
    }

    public void setCreator(List<RoomCreator> creator) {
        this.creator = creator;
    }

    public List<RoomCreator> getCaller() {
        return this.caller;
    }

    public void setCaller(List<RoomCreator> caller) {
        this.caller = caller;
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

    public String getCustomizeAddress() {
        return this.customizeAddress;
    }

    public void setCustomizeAddress(String customizeAddress) {
        this.customizeAddress = customizeAddress;
    }

    public List<MeetingAddress> getAddress() {
        return this.address;
    }

    public void setAddress(List<MeetingAddress> address) {
        this.address = address;
    }

    public String getMtDesc() {
        return this.mtDesc;
    }

    public void setMtDesc(String mtDesc) {
        this.mtDesc = mtDesc;
    }

    public Integer getMtStatus() {
        return this.mtStatus;
    }

    public void setMtStatus(Integer mtStatus) {
        this.mtStatus = mtStatus;
    }

    public List<MeetingType> getMtType() {
        return this.mtType;
    }

    public void setMtType(List<MeetingType> mtType) {
        this.mtType = mtType;
    }

    public List<String> getOrgMembers() {
        return this.orgMembers;
    }

    public void setOrgMembers(List<String> orgMembers) {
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
}

