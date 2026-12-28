
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;
import java.util.List;

public class MainlineTask
implements Serializable {
    private String name;
    private String content;
    private boolean locked;
    private String module;
    private boolean watched;
    private MainlineCommonFormData commonFormData;
    private MainlineTaskTypeFormData taskTypeFormData;
    private List<BelongMainline> belongMainlines;
    private String lastCommentTime;
    private boolean lockable;
    private Long beginDate;
    private Long dueDate;
    private Long finishTime;
    private String priority;
    private MainlineManager manager;
    private Long stage;
    private int progress;
    private String status;
    private String createTime;
    private String tailnum;
    private MainlineCreator creator;
    private String id;
    private boolean isDelete;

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

    public MainlineCommonFormData getCommonFormData() {
        return this.commonFormData;
    }

    public void setCommonFormData(MainlineCommonFormData commonFormData) {
        this.commonFormData = commonFormData;
    }

    public MainlineTaskTypeFormData getTaskTypeFormData() {
        return this.taskTypeFormData;
    }

    public void setTaskTypeFormData(MainlineTaskTypeFormData taskTypeFormData) {
        this.taskTypeFormData = taskTypeFormData;
    }

    public List<BelongMainline> getBelongMainlines() {
        return this.belongMainlines;
    }

    public void setBelongMainlines(List<BelongMainline> belongMainlines) {
        this.belongMainlines = belongMainlines;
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

    public Long getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(Long beginDate) {
        this.beginDate = beginDate;
    }

    public Long getDueDate() {
        return this.dueDate;
    }

    public void setDueDate(Long dueDate) {
        this.dueDate = dueDate;
    }

    public Long getFinishTime() {
        return this.finishTime;
    }

    public void setFinishTime(Long finishTime) {
        this.finishTime = finishTime;
    }

    public String getPriority() {
        return this.priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public MainlineManager getManager() {
        return this.manager;
    }

    public void setManager(MainlineManager manager) {
        this.manager = manager;
    }

    public Long getStage() {
        return this.stage;
    }

    public void setStage(Long stage) {
        this.stage = stage;
    }

    public int getProgress() {
        return this.progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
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

    public String getTailnum() {
        return this.tailnum;
    }

    public void setTailnum(String tailnum) {
        this.tailnum = tailnum;
    }

    public MainlineCreator getCreator() {
        return this.creator;
    }

    public void setCreator(MainlineCreator creator) {
        this.creator = creator;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isDelete() {
        return this.isDelete;
    }

    public void setDelete(boolean delete) {
        this.isDelete = delete;
    }
}

