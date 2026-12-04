
package com.bory.weaver.pojo.task.params;

import com.bory.weaver.pojo.task.params.vo.PropertyDataList;
import com.bory.weaver.pojo.task.params.vo.TaskFillRecord;

import java.io.Serializable;
import java.util.List;

public class TaskVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private String name;
    private String content;
    private String group;
    private String commonFormData;
    private Long formId;
    private String taskTypeFormData;
    private Long parentId;
    private Long id;
    private String deleteType;
    private String propertyName;
    private String propertyValue;
    private boolean containsSub;
    private String beginDateStr;
    private String endDateStr;
    private String type;
    private String queryParams;
    private String taskTypeId;
    private String startTime;
    private String endTime;
    private String bmFollowParent;
    private String workingTimeDate;
    private String dateType;
    private String taskId;
    private String userId;
    private List<TaskFillRecord> fillRecords;
    private List<Long> fillRecordIds;
    private List<PropertyDataList> propertyDataList;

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

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getGroup() {
        return this.group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public String getCommonFormData() {
        return this.commonFormData;
    }

    public void setCommonFormData(String commonFormData) {
        this.commonFormData = commonFormData;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public String getTaskTypeFormData() {
        return this.taskTypeFormData;
    }

    public void setTaskTypeFormData(String taskTypeFormData) {
        this.taskTypeFormData = taskTypeFormData;
    }

    public Long getParentId() {
        return this.parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(String deleteType) {
        this.deleteType = deleteType;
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

    public boolean isContainsSub() {
        return this.containsSub;
    }

    public void setContainsSub(boolean containsSub) {
        this.containsSub = containsSub;
    }

    public String getBeginDateStr() {
        return this.beginDateStr;
    }

    public void setBeginDateStr(String beginDateStr) {
        this.beginDateStr = beginDateStr;
    }

    public String getEndDateStr() {
        return this.endDateStr;
    }

    public void setEndDateStr(String endDateStr) {
        this.endDateStr = endDateStr;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getQueryParams() {
        return this.queryParams;
    }

    public void setQueryParams(String queryParams) {
        this.queryParams = queryParams;
    }

    public String getTaskTypeId() {
        return this.taskTypeId;
    }

    public void setTaskTypeId(String taskTypeId) {
        this.taskTypeId = taskTypeId;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return this.endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public String getBmFollowParent() {
        return this.bmFollowParent;
    }

    public void setBmFollowParent(String bmFollowParent) {
        this.bmFollowParent = bmFollowParent;
    }

    public String getWorkingTimeDate() {
        return this.workingTimeDate;
    }

    public void setWorkingTimeDate(String workingTimeDate) {
        this.workingTimeDate = workingTimeDate;
    }

    public String getDateType() {
        return this.dateType;
    }

    public void setDateType(String dateType) {
        this.dateType = dateType;
    }

    public String getTaskId() {
        return this.taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public List<TaskFillRecord> getFillRecords() {
        return this.fillRecords;
    }

    public void setFillRecords(List<TaskFillRecord> fillRecords) {
        this.fillRecords = fillRecords;
    }

    public List<Long> getFillRecordIds() {
        return this.fillRecordIds;
    }

    public void setFillRecordIds(List<Long> fillRecordIds) {
        this.fillRecordIds = fillRecordIds;
    }

    public List<PropertyDataList> getPropertyDataList() {
        return this.propertyDataList;
    }

    public void setPropertyDataList(List<PropertyDataList> propertyDataList) {
        this.propertyDataList = propertyDataList;
    }
}

