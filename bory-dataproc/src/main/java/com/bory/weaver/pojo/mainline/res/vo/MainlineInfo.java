
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;

public class MainlineInfo
implements Serializable {
    private String createTime;
    private MainlineCreator creator;
    private boolean delete;
    private Integer deleteType;
    private String description;
    private String endTime;
    private boolean finished;
    private Long id;
    private boolean lockable;
    private boolean locked;
    private MainlineManager manager;
    private String module;
    private String name;
    private MainlineOtherData otherData;
    private String startTime;
    private String status;
    private String targetName;
    private String tenantKey;
    private String updateTime;
    private String percentFinished;
    private Long groupId;
    private String groupName;
    private String icon;

    public Long getGroupId() {
        return this.groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return this.groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getIcon() {
        return this.icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getPercentFinished() {
        return this.percentFinished;
    }

    public void setPercentFinished(String percentFinished) {
        this.percentFinished = percentFinished;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public MainlineCreator getCreator() {
        return this.creator;
    }

    public void setCreator(MainlineCreator creator) {
        this.creator = creator;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEndTime() {
        return this.endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public boolean isFinished() {
        return this.finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public boolean isLockable() {
        return this.lockable;
    }

    public void setLockable(boolean lockable) {
        this.lockable = lockable;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public MainlineManager getManager() {
        return this.manager;
    }

    public void setManager(MainlineManager manager) {
        this.manager = manager;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MainlineOtherData getOtherData() {
        return this.otherData;
    }

    public void setOtherData(MainlineOtherData otherData) {
        this.otherData = otherData;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTargetName() {
        return this.targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }
}

