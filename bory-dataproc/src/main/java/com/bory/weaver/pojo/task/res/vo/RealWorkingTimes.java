
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class RealWorkingTimes
implements Serializable {
    private Long taskId;
    private String mainlineName;
    private String parentName;
    private String createTime;
    private String updateTime;
    private String taskName;
    private Long id;
    private CreateUser createUser;
    private Double workingTime;
    private String description;
    private Long userId;
    private String userName;
    private String workingTimeDate;
    private Long mainlineId;
    private Long parentId;
    private UpdateUser updateUser;

    public Long getTaskId() {
        return this.taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getMainlineName() {
        return this.mainlineName;
    }

    public void setMainlineName(String mainlineName) {
        this.mainlineName = mainlineName;
    }

    public String getParentName() {
        return this.parentName;
    }

    public void setParentName(String parentName) {
        this.parentName = parentName;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getTaskName() {
        return this.taskName;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CreateUser getCreateUser() {
        return this.createUser;
    }

    public void setCreateUser(CreateUser createUser) {
        this.createUser = createUser;
    }

    public Double getWorkingTime() {
        return this.workingTime;
    }

    public void setWorkingTime(Double workingTime) {
        this.workingTime = workingTime;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public String getWorkingTimeDate() {
        return this.workingTimeDate;
    }

    public void setWorkingTimeDate(String workingTimeDate) {
        this.workingTimeDate = workingTimeDate;
    }

    public Long getMainlineId() {
        return this.mainlineId;
    }

    public void setMainlineId(Long mainlineId) {
        this.mainlineId = mainlineId;
    }

    public Long getParentId() {
        return this.parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public UpdateUser getUpdateUser() {
        return this.updateUser;
    }

    public void setUpdateUser(UpdateUser updateUser) {
        this.updateUser = updateUser;
    }
}

