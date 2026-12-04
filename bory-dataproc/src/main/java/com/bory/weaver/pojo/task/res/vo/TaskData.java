
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class TaskData
implements Serializable {
    private String tenantKey;
    private Long updateUser;
    private String description;
    private String updateTime;
    private String workingTime;
    private String workingTimeDate;
    private String workingTimeDateEnd;
    private String userName;
    private String shareType;
    private Long userId;
    private String createTime;
    private Long createUser;
    private Long id;
    private Long taskId;

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public Long getUpdateUser() {
        return this.updateUser;
    }

    public void setUpdateUser(Long updateUser) {
        this.updateUser = updateUser;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getWorkingTime() {
        return this.workingTime;
    }

    public void setWorkingTime(String workingTime) {
        this.workingTime = workingTime;
    }

    public String getWorkingTimeDate() {
        return this.workingTimeDate;
    }

    public void setWorkingTimeDate(String workingTimeDate) {
        this.workingTimeDate = workingTimeDate;
    }

    public String getWorkingTimeDateEnd() {
        return this.workingTimeDateEnd;
    }

    public void setWorkingTimeDateEnd(String workingTimeDateEnd) {
        this.workingTimeDateEnd = workingTimeDateEnd;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getShareType() {
        return this.shareType;
    }

    public void setShareType(String shareType) {
        this.shareType = shareType;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public Long getCreateUser() {
        return this.createUser;
    }

    public void setCreateUser(Long createUser) {
        this.createUser = createUser;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return this.taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }
}

