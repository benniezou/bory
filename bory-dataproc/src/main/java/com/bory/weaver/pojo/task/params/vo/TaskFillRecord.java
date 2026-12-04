
package com.bory.weaver.pojo.task.params.vo;

import java.io.Serializable;

public class TaskFillRecord
implements Serializable {
    private String taskId;
    private String userId;
    private Integer workingTime;
    private String workingTimeDate;
    private String description;
    private String id;

    public TaskFillRecord(String id, Integer workingTime, String description) {
        this.workingTime = workingTime;
        this.description = description;
        this.id = id;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public TaskFillRecord() {
    }

    public TaskFillRecord(String taskId, String userId, Integer workingTime, String workingTimeDate, String description) {
        this.taskId = taskId;
        this.userId = userId;
        this.workingTime = workingTime;
        this.workingTimeDate = workingTimeDate;
        this.description = description;
    }

    public TaskFillRecord(String taskId, String userId, Integer workingTime, String workingTimeDate, String description, String id) {
        this.taskId = taskId;
        this.userId = userId;
        this.workingTime = workingTime;
        this.workingTimeDate = workingTimeDate;
        this.description = description;
        this.id = id;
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

    public Integer getWorkingTime() {
        return this.workingTime;
    }

    public void setWorkingTime(Integer workingTime) {
        this.workingTime = workingTime;
    }

    public String getWorkingTimeDate() {
        return this.workingTimeDate;
    }

    public void setWorkingTimeDate(String workingTimeDate) {
        this.workingTimeDate = workingTimeDate;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}

