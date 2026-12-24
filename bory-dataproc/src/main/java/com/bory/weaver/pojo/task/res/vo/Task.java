
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class Task
implements Serializable {
    private String tenantKey;
    private String name;
    private String content;
    private boolean locked;
    private CommonForm commonForm;
    private String module;
    private boolean watched;
    private CommonFormData commonFormData;
    private CommonForm taskTypeForm;
    private Map<String, String> taskTypeFormData;
    private List<BelongMainline> belongMainlines;
    private String lastUpdateTime;
    private String lastCommentTime;
    private boolean lockable;
    private Parent parent;
    private String dueDate;
    private String priority;
    private Manager manager;
    private Long sn;
    private Integer parentIndex;
    private String status;
    private String createTime;
    private List<Subtasks> subtasks;
    private Creator creator;
    private String id;
    private boolean isDelete;

    public List<BelongMainline> getBelongMainlines() {
        return this.belongMainlines;
    }

    public void setBelongMainlines(List<BelongMainline> belongMainlines) {
        this.belongMainlines = belongMainlines;
    }

    public CommonForm getTaskTypeForm() {
        return this.taskTypeForm;
    }

    public void setTaskTypeForm(CommonForm taskTypeForm) {
        this.taskTypeForm = taskTypeForm;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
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

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public CommonForm getCommonForm() {
        return this.commonForm;
    }

    public void setCommonForm(CommonForm commonForm) {
        this.commonForm = commonForm;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public boolean isWatched() {
        return this.watched;
    }

    public void setWatched(boolean watched) {
        this.watched = watched;
    }

    public CommonFormData getCommonFormData() {
        return this.commonFormData;
    }

    public void setCommonFormData(CommonFormData commonFormData) {
        this.commonFormData = commonFormData;
    }

    public Map<String, String> getTaskTypeFormData() {
        return this.taskTypeFormData;
    }

    public void setTaskTypeFormData(Map<String, String> taskTypeFormData) {
        this.taskTypeFormData = taskTypeFormData;
    }

    public String getLastUpdateTime() {
        return this.lastUpdateTime;
    }

    public void setLastUpdateTime(String lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }

    public String getLastCommentTime() {
        return this.lastCommentTime;
    }

    public void setLastCommentTime(String lastCommentTime) {
        this.lastCommentTime = lastCommentTime;
    }

    public boolean isLockable() {
        return this.lockable;
    }

    public void setLockable(boolean lockable) {
        this.lockable = lockable;
    }

    public Parent getParent() {
        return this.parent;
    }

    public void setParent(Parent parent) {
        this.parent = parent;
    }

    public String getDueDate() {
        return this.dueDate;
    }

    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public String getPriority() {
        return this.priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Manager getManager() {
        return this.manager;
    }

    public void setManager(Manager manager) {
        this.manager = manager;
    }

    public Long getSn() {
        return this.sn;
    }

    public void setSn(Long sn) {
        this.sn = sn;
    }

    public Integer getParentIndex() {
        return this.parentIndex;
    }

    public void setParentIndex(Integer parentIndex) {
        this.parentIndex = parentIndex;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public List<Subtasks> getSubtasks() {
        return this.subtasks;
    }

    public void setSubtasks(List<Subtasks> subtasks) {
        this.subtasks = subtasks;
    }

    public Creator getCreator() {
        return this.creator;
    }

    public void setCreator(Creator creator) {
        this.creator = creator;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean getIsDelete() {
        return this.isDelete;
    }

    public void setIsDelete(boolean delete) {
        this.isDelete = delete;
    }
}

