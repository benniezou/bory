
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocSaveData
implements Serializable {
    private String client;
    private DocData document;
    private boolean displayTemplateEnabled;
    private String userId;
    private String folderId;
    private boolean createNewVersion;
    private boolean enableSizeVersion;
    private int editActiveTime;
    private boolean processEvent;
    private boolean blackWords;
    private List<String> delIdList;
    private boolean canSendMsg;
    private Integer deleteStatus;
    private boolean showAccess;
    private boolean shouldRefresh;
    private DocResultMap resultMap;

    public DocResultMap getResultMap() {
        return this.resultMap;
    }

    public void setResultMap(DocResultMap resultMap) {
        this.resultMap = resultMap;
    }

    public String getClient() {
        return this.client;
    }

    public void setClient(String client) {
        this.client = client;
    }

    public DocData getDocument() {
        return this.document;
    }

    public void setDocument(DocData document) {
        this.document = document;
    }

    public boolean isDisplayTemplateEnabled() {
        return this.displayTemplateEnabled;
    }

    public void setDisplayTemplateEnabled(boolean displayTemplateEnabled) {
        this.displayTemplateEnabled = displayTemplateEnabled;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getFolderId() {
        return this.folderId;
    }

    public void setFolderId(String folderId) {
        this.folderId = folderId;
    }

    public boolean isCreateNewVersion() {
        return this.createNewVersion;
    }

    public void setCreateNewVersion(boolean createNewVersion) {
        this.createNewVersion = createNewVersion;
    }

    public boolean isEnableSizeVersion() {
        return this.enableSizeVersion;
    }

    public void setEnableSizeVersion(boolean enableSizeVersion) {
        this.enableSizeVersion = enableSizeVersion;
    }

    public int getEditActiveTime() {
        return this.editActiveTime;
    }

    public void setEditActiveTime(int editActiveTime) {
        this.editActiveTime = editActiveTime;
    }

    public boolean isProcessEvent() {
        return this.processEvent;
    }

    public void setProcessEvent(boolean processEvent) {
        this.processEvent = processEvent;
    }

    public boolean isBlackWords() {
        return this.blackWords;
    }

    public void setBlackWords(boolean blackWords) {
        this.blackWords = blackWords;
    }

    public List<String> getDelIdList() {
        return this.delIdList;
    }

    public void setDelIdList(List<String> delIdList) {
        this.delIdList = delIdList;
    }

    public boolean isCanSendMsg() {
        return this.canSendMsg;
    }

    public void setCanSendMsg(boolean canSendMsg) {
        this.canSendMsg = canSendMsg;
    }

    public Integer getDeleteStatus() {
        return this.deleteStatus;
    }

    public void setDeleteStatus(Integer deleteStatus) {
        this.deleteStatus = deleteStatus;
    }

    public boolean isShowAccess() {
        return this.showAccess;
    }

    public void setShowAccess(boolean showAccess) {
        this.showAccess = showAccess;
    }

    public boolean isShouldRefresh() {
        return this.shouldRefresh;
    }

    public void setShouldRefresh(boolean shouldRefresh) {
        this.shouldRefresh = shouldRefresh;
    }
}

