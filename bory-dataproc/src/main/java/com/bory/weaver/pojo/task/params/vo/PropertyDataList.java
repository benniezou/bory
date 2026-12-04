
package com.bory.weaver.pojo.task.params.vo;

import java.io.Serializable;
import java.util.List;

public class PropertyDataList
implements Serializable {
    private Long id;
    private String name;
    private String status;
    private String content;
    private String beginDate;
    private String dueDate;
    private Double progress;
    private String priority;
    private Long parentId;
    private Long taskTypeForm;
    private Long manager;
    private List<Long> participanterIds;
    private List<SharerIds> sharerIds;
    private boolean locked;
    private boolean milestone;
    private Long mainlineId;
    private String group;
    private String attachments;
    private EntityRemind entityRemind;
    private EntityRepeatWeb entityRepeatWeb;
    private Long formId;
    private String commonFormData;
    private String taskTypeFormData;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(String beginDate) {
        this.beginDate = beginDate;
    }

    public String getDueDate() {
        return this.dueDate;
    }

    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public Double getProgress() {
        return this.progress;
    }

    public void setProgress(Double progress) {
        this.progress = progress;
    }

    public String getPriority() {
        return this.priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Long getParentId() {
        return this.parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public Long getTaskTypeForm() {
        return this.taskTypeForm;
    }

    public void setTaskTypeForm(Long taskTypeForm) {
        this.taskTypeForm = taskTypeForm;
    }

    public Long getManager() {
        return this.manager;
    }

    public void setManager(Long manager) {
        this.manager = manager;
    }

    public List<Long> getParticipanterIds() {
        return this.participanterIds;
    }

    public void setParticipanterIds(List<Long> participanterIds) {
        this.participanterIds = participanterIds;
    }

    public List<SharerIds> getSharerIds() {
        return this.sharerIds;
    }

    public void setSharerIds(List<SharerIds> sharerIds) {
        this.sharerIds = sharerIds;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public boolean isMilestone() {
        return this.milestone;
    }

    public void setMilestone(boolean milestone) {
        this.milestone = milestone;
    }

    public Long getMainlineId() {
        return this.mainlineId;
    }

    public void setMainlineId(Long mainlineId) {
        this.mainlineId = mainlineId;
    }

    public String getGroup() {
        return this.group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public String getAttachments() {
        return this.attachments;
    }

    public void setAttachments(String attachments) {
        this.attachments = attachments;
    }

    public EntityRemind getEntityRemind() {
        return this.entityRemind;
    }

    public void setEntityRemind(EntityRemind entityRemind) {
        this.entityRemind = entityRemind;
    }

    public EntityRepeatWeb getEntityRepeatWeb() {
        return this.entityRepeatWeb;
    }

    public void setEntityRepeatWeb(EntityRepeatWeb entityRepeatWeb) {
        this.entityRepeatWeb = entityRepeatWeb;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public String getCommonFormData() {
        return this.commonFormData;
    }

    public void setCommonFormData(String commonFormData) {
        this.commonFormData = commonFormData;
    }

    public String getTaskTypeFormData() {
        return this.taskTypeFormData;
    }

    public void setTaskTypeFormData(String taskTypeFormData) {
        this.taskTypeFormData = taskTypeFormData;
    }
}

