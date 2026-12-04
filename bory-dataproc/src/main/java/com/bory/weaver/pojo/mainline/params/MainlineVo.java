
package com.bory.weaver.pojo.mainline.params;

import java.io.Serializable;

public class MainlineVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private String name;
    private String description;
    private String startTime;
    private String endTime;
    private String commonFormData;
    private Long formId;
    private String mainlineGroupFormData;
    private Long id;
    private String propertyName;
    private String propertyValue;
    private String beginDateStr;
    private String endDateStr;
    private boolean containFinished;
    private String linkModule;
    private String groupId;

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

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public String getMainlineGroupFormData() {
        return this.mainlineGroupFormData;
    }

    public void setMainlineGroupFormData(String mainlineGroupFormData) {
        this.mainlineGroupFormData = mainlineGroupFormData;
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

    public boolean isContainFinished() {
        return this.containFinished;
    }

    public void setContainFinished(boolean containFinished) {
        this.containFinished = containFinished;
    }

    public String getLinkModule() {
        return this.linkModule;
    }

    public void setLinkModule(String linkModule) {
        this.linkModule = linkModule;
    }

    public String getGroupId() {
        return this.groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }
}

