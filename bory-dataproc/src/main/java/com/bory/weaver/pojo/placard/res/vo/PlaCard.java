
package com.bory.weaver.pojo.placard.res.vo;

import java.io.Serializable;

public class PlaCard
implements Serializable {
    private String id;
    private PlaCreator creator;
    private String createDate;
    private String name;
    private String content;
    private String publishTime;
    private String contentHtml;
    private boolean unread;
    private String timingStr;
    private String status;
    private String updateTime;
    private String notityScope;
    private Integer commentCount;
    private String tenantKey;
    private boolean watched;
    private boolean finished;
    private String classifyId;
    private boolean delete;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public PlaCreator getCreator() {
        return this.creator;
    }

    public void setCreator(PlaCreator creator) {
        this.creator = creator;
    }

    public String getCreateDate() {
        return this.createDate;
    }

    public void setCreateDate(String createDate) {
        this.createDate = createDate;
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

    public String getPublishTime() {
        return this.publishTime;
    }

    public void setPublishTime(String publishTime) {
        this.publishTime = publishTime;
    }

    public String getContentHtml() {
        return this.contentHtml;
    }

    public void setContentHtml(String contentHtml) {
        this.contentHtml = contentHtml;
    }

    public boolean isUnread() {
        return this.unread;
    }

    public void setUnread(boolean unread) {
        this.unread = unread;
    }

    public String getTimingStr() {
        return this.timingStr;
    }

    public void setTimingStr(String timingStr) {
        this.timingStr = timingStr;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getNotityScope() {
        return this.notityScope;
    }

    public void setNotityScope(String notityScope) {
        this.notityScope = notityScope;
    }

    public Integer getCommentCount() {
        return this.commentCount;
    }

    public void setCommentCount(Integer commentCount) {
        this.commentCount = commentCount;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public boolean isWatched() {
        return this.watched;
    }

    public void setWatched(boolean watched) {
        this.watched = watched;
    }

    public boolean isFinished() {
        return this.finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }

    public String getClassifyId() {
        return this.classifyId;
    }

    public void setClassifyId(String classifyId) {
        this.classifyId = classifyId;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

