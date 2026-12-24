
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;
import java.util.List;

public class AttendResultVo
implements Serializable {
    private List<String> dates;
    private List<AbsentHour> absentHours;
    private List<AbsenceDay> absenceDays;
    private List<UnSign> unSigns;
    private List<Late> lates;
    private List<EarlyOut> earlyOuts;
    private String result;
    private String signTime;
    private String reason;
    private String attendStatus;
    private String period;
    private String appealDay;
    private String handleUserId;
    private String handleTime;
    private String attendDay;
    private Long userId;
    private String userName;
    private List<String> planDays;
    private List<String> workDays;
    private List<PlanWorkTime> planWorkTimes;
    private List<String> normalWorkDays;
    private List<WorkItem> workItems;
    private List<String> days;
    private List<LeaveItem> leaveItems;
    private List<BtItem> btItems;
    private List<OutItem> outItems;
    private String absence;
    private String weekendBt;
    private String holidayBt;
    private String weekendOvertime;
    private List<Vacation> vacation;
    private String holidayOvertime;
    private String planTime;
    private String actualWork;
    private String workTime;
    private String workOvertime;
    private Integer diffDays;
    private String holidayWork;
    private Integer lateNum;
    private String workBt;
    private List<Overtime> overtimes;
    private String vacationId;
    private String vacationName;
    private List<VacationBalance> vacationData;
    private String date;
    private Long empId;
    private String signStatus;
    private String signStatusName;

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public Long getEmpId() {
        return this.empId;
    }

    public void setEmpId(Long empId) {
        this.empId = empId;
    }

    public String getSignStatus() {
        return this.signStatus;
    }

    public void setSignStatus(String signStatus) {
        this.signStatus = signStatus;
    }

    public String getSignStatusName() {
        return this.signStatusName;
    }

    public void setSignStatusName(String signStatusName) {
        this.signStatusName = signStatusName;
    }

    public String getVacationId() {
        return this.vacationId;
    }

    public void setVacationId(String vacationId) {
        this.vacationId = vacationId;
    }

    public String getVacationName() {
        return this.vacationName;
    }

    public void setVacationName(String vacationName) {
        this.vacationName = vacationName;
    }

    public List<VacationBalance> getVacationData() {
        return this.vacationData;
    }

    public void setVacationData(List<VacationBalance> vacationData) {
        this.vacationData = vacationData;
    }

    public List<Overtime> getOvertimes() {
        return this.overtimes;
    }

    public void setOvertimes(List<Overtime> overtimes) {
        this.overtimes = overtimes;
    }

    public String getAbsence() {
        return this.absence;
    }

    public void setAbsence(String absence) {
        this.absence = absence;
    }

    public String getWeekendBt() {
        return this.weekendBt;
    }

    public void setWeekendBt(String weekendBt) {
        this.weekendBt = weekendBt;
    }

    public String getHolidayBt() {
        return this.holidayBt;
    }

    public void setHolidayBt(String holidayBt) {
        this.holidayBt = holidayBt;
    }

    public String getWeekendOvertime() {
        return this.weekendOvertime;
    }

    public void setWeekendOvertime(String weekendOvertime) {
        this.weekendOvertime = weekendOvertime;
    }

    public List<Vacation> getVacation() {
        return this.vacation;
    }

    public void setVacation(List<Vacation> vacation) {
        this.vacation = vacation;
    }

    public String getHolidayOvertime() {
        return this.holidayOvertime;
    }

    public void setHolidayOvertime(String holidayOvertime) {
        this.holidayOvertime = holidayOvertime;
    }

    public String getPlanTime() {
        return this.planTime;
    }

    public void setPlanTime(String planTime) {
        this.planTime = planTime;
    }

    public String getActualWork() {
        return this.actualWork;
    }

    public void setActualWork(String actualWork) {
        this.actualWork = actualWork;
    }

    public String getWorkTime() {
        return this.workTime;
    }

    public void setWorkTime(String workTime) {
        this.workTime = workTime;
    }

    public String getWorkOvertime() {
        return this.workOvertime;
    }

    public void setWorkOvertime(String workOvertime) {
        this.workOvertime = workOvertime;
    }

    public Integer getDiffDays() {
        return this.diffDays;
    }

    public void setDiffDays(Integer diffDays) {
        this.diffDays = diffDays;
    }

    public String getHolidayWork() {
        return this.holidayWork;
    }

    public void setHolidayWork(String holidayWork) {
        this.holidayWork = holidayWork;
    }

    public Integer getLateNum() {
        return this.lateNum;
    }

    public void setLateNum(Integer lateNum) {
        this.lateNum = lateNum;
    }

    public String getWorkBt() {
        return this.workBt;
    }

    public void setWorkBt(String workBt) {
        this.workBt = workBt;
    }

    public List<OutItem> getOutItems() {
        return this.outItems;
    }

    public void setOutItems(List<OutItem> outItems) {
        this.outItems = outItems;
    }

    public List<BtItem> getBtItems() {
        return this.btItems;
    }

    public void setBtItems(List<BtItem> btItems) {
        this.btItems = btItems;
    }

    public List<LeaveItem> getLeaveItems() {
        return this.leaveItems;
    }

    public void setLeaveItems(List<LeaveItem> leaveItems) {
        this.leaveItems = leaveItems;
    }

    public List<WorkItem> getWorkItems() {
        return this.workItems;
    }

    public void setWorkItems(List<WorkItem> workItems) {
        this.workItems = workItems;
    }

    public List<String> getDays() {
        return this.days;
    }

    public void setDays(List<String> days) {
        this.days = days;
    }

    public List<String> getPlanDays() {
        return this.planDays;
    }

    public void setPlanDays(List<String> planDays) {
        this.planDays = planDays;
    }

    public List<String> getWorkDays() {
        return this.workDays;
    }

    public void setWorkDays(List<String> workDays) {
        this.workDays = workDays;
    }

    public List<PlanWorkTime> getPlanWorkTimes() {
        return this.planWorkTimes;
    }

    public void setPlanWorkTimes(List<PlanWorkTime> planWorkTimes) {
        this.planWorkTimes = planWorkTimes;
    }

    public List<String> getNormalWorkDays() {
        return this.normalWorkDays;
    }

    public void setNormalWorkDays(List<String> normalWorkDays) {
        this.normalWorkDays = normalWorkDays;
    }

    public String getResult() {
        return this.result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getSignTime() {
        return this.signTime;
    }

    public void setSignTime(String signTime) {
        this.signTime = signTime;
    }

    public String getReason() {
        return this.reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getAttendStatus() {
        return this.attendStatus;
    }

    public void setAttendStatus(String attendStatus) {
        this.attendStatus = attendStatus;
    }

    public String getPeriod() {
        return this.period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getAppealDay() {
        return this.appealDay;
    }

    public void setAppealDay(String appealDay) {
        this.appealDay = appealDay;
    }

    public String getHandleUserId() {
        return this.handleUserId;
    }

    public void setHandleUserId(String handleUserId) {
        this.handleUserId = handleUserId;
    }

    public String getHandleTime() {
        return this.handleTime;
    }

    public void setHandleTime(String handleTime) {
        this.handleTime = handleTime;
    }

    public String getAttendDay() {
        return this.attendDay;
    }

    public void setAttendDay(String attendDay) {
        this.attendDay = attendDay;
    }

    public List<EarlyOut> getEarlyOuts() {
        return this.earlyOuts;
    }

    public void setEarlyOuts(List<EarlyOut> earlyOuts) {
        this.earlyOuts = earlyOuts;
    }

    public List<Late> getLates() {
        return this.lates;
    }

    public void setLates(List<Late> lates) {
        this.lates = lates;
    }

    public List<UnSign> getUnSigns() {
        return this.unSigns;
    }

    public void setUnSigns(List<UnSign> unSigns) {
        this.unSigns = unSigns;
    }

    public List<AbsentHour> getAbsentHours() {
        return this.absentHours;
    }

    public void setAbsentHours(List<AbsentHour> absentHours) {
        this.absentHours = absentHours;
    }

    public List<AbsenceDay> getAbsenceDays() {
        return this.absenceDays;
    }

    public void setAbsenceDays(List<AbsenceDay> absenceDays) {
        this.absenceDays = absenceDays;
    }

    public List<String> getDates() {
        return this.dates;
    }

    public void setDates(List<String> dates) {
        this.dates = dates;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }
}

