
package com.bory.weaver.pojo.task.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.task.res.vo.*;

import java.util.List;

public class TaskResultVo
extends MessageResult {
    private Long taskId;
    private List<Task> task;
    private List<TaskType> taskTypes;
    private FormInfo formInfo;
    private List<Task> tasks;
    private List<RealWorkingTimes> realWorkingTimes;
    private List<TaskData> data;

    public Long getTaskId() {
        return this.taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public List<Task> getTask() {
        return this.task;
    }

    public void setTask(List<Task> task) {
        this.task = task;
    }

    public List<TaskType> getTaskTypes() {
        return this.taskTypes;
    }

    public void setTaskTypes(List<TaskType> taskTypes) {
        this.taskTypes = taskTypes;
    }

    public FormInfo getFormInfo() {
        return this.formInfo;
    }

    public void setFormInfo(FormInfo formInfo) {
        this.formInfo = formInfo;
    }

    public List<Task> getTasks() {
        return this.tasks;
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = tasks;
    }

    public List<RealWorkingTimes> getRealWorkingTimes() {
        return this.realWorkingTimes;
    }

    public void setRealWorkingTimes(List<RealWorkingTimes> realWorkingTimes) {
        this.realWorkingTimes = realWorkingTimes;
    }

    public List<TaskData> getData() {
        return this.data;
    }

    public void setData(List<TaskData> data) {
        this.data = data;
    }
}

