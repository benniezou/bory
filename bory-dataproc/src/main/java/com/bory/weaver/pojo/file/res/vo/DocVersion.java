
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocVersion
implements Serializable {
    private String creator;
    private String versionDesc;
    private String creatorName;
    private boolean restoreDocument;
    private String versionNumber;
    private boolean currentVersion;
    private boolean viewDocument;
    private String docStatusSpan;
    private String createTime;
    private Integer doc_status;
    private String name;
    private String id;
    private String lastUpdateTime;

    public String getCreator() {
        return this.creator;
    }

    public void setCreator(String creator) {
        this.creator = creator;
    }

    public String getVersionDesc() {
        return this.versionDesc;
    }

    public void setVersionDesc(String versionDesc) {
        this.versionDesc = versionDesc;
    }

    public String getCreatorName() {
        return this.creatorName;
    }

    public void setCreatorName(String creatorName) {
        this.creatorName = creatorName;
    }

    public boolean isRestoreDocument() {
        return this.restoreDocument;
    }

    public void setRestoreDocument(boolean restoreDocument) {
        this.restoreDocument = restoreDocument;
    }

    public String getVersionNumber() {
        return this.versionNumber;
    }

    public void setVersionNumber(String versionNumber) {
        this.versionNumber = versionNumber;
    }

    public boolean isCurrentVersion() {
        return this.currentVersion;
    }

    public void setCurrentVersion(boolean currentVersion) {
        this.currentVersion = currentVersion;
    }

    public boolean isViewDocument() {
        return this.viewDocument;
    }

    public void setViewDocument(boolean viewDocument) {
        this.viewDocument = viewDocument;
    }

    public String getDocStatusSpan() {
        return this.docStatusSpan;
    }

    public void setDocStatusSpan(String docStatusSpan) {
        this.docStatusSpan = docStatusSpan;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public Integer getDoc_status() {
        return this.doc_status;
    }

    public void setDoc_status(Integer doc_status) {
        this.doc_status = doc_status;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLastUpdateTime() {
        return this.lastUpdateTime;
    }

    public void setLastUpdateTime(String lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }
}

