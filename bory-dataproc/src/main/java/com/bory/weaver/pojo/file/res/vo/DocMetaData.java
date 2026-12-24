
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocMetaData
implements Serializable {
    private boolean canPreview;
    private String type;
    private String folderType;
    private String fileSize;
    private String readableFileSize;
    private boolean currentUserIsAuthor;
    private String id;
    private Integer docStatus;
    private String docStatusName;
    private boolean canCancel;
    private boolean canReopenCancel;
    private boolean forcedCheckIn;
    private boolean canEdit;
    private boolean canMattersForward;
    private boolean canDownload;
    private boolean canUrging;
    private boolean office;

    public boolean isCanPreview() {
        return this.canPreview;
    }

    public void setCanPreview(boolean canPreview) {
        this.canPreview = canPreview;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getFolderType() {
        return this.folderType;
    }

    public void setFolderType(String folderType) {
        this.folderType = folderType;
    }

    public String getFileSize() {
        return this.fileSize;
    }

    public void setFileSize(String fileSize) {
        this.fileSize = fileSize;
    }

    public String getReadableFileSize() {
        return this.readableFileSize;
    }

    public void setReadableFileSize(String readableFileSize) {
        this.readableFileSize = readableFileSize;
    }

    public boolean isCurrentUserIsAuthor() {
        return this.currentUserIsAuthor;
    }

    public void setCurrentUserIsAuthor(boolean currentUserIsAuthor) {
        this.currentUserIsAuthor = currentUserIsAuthor;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Integer getDocStatus() {
        return this.docStatus;
    }

    public void setDocStatus(Integer docStatus) {
        this.docStatus = docStatus;
    }

    public String getDocStatusName() {
        return this.docStatusName;
    }

    public void setDocStatusName(String docStatusName) {
        this.docStatusName = docStatusName;
    }

    public boolean isCanCancel() {
        return this.canCancel;
    }

    public void setCanCancel(boolean canCancel) {
        this.canCancel = canCancel;
    }

    public boolean isCanReopenCancel() {
        return this.canReopenCancel;
    }

    public void setCanReopenCancel(boolean canReopenCancel) {
        this.canReopenCancel = canReopenCancel;
    }

    public boolean isForcedCheckIn() {
        return this.forcedCheckIn;
    }

    public void setForcedCheckIn(boolean forcedCheckIn) {
        this.forcedCheckIn = forcedCheckIn;
    }

    public boolean isCanEdit() {
        return this.canEdit;
    }

    public void setCanEdit(boolean canEdit) {
        this.canEdit = canEdit;
    }

    public boolean isCanMattersForward() {
        return this.canMattersForward;
    }

    public void setCanMattersForward(boolean canMattersForward) {
        this.canMattersForward = canMattersForward;
    }

    public boolean isCanDownload() {
        return this.canDownload;
    }

    public void setCanDownload(boolean canDownload) {
        this.canDownload = canDownload;
    }

    public boolean isCanUrging() {
        return this.canUrging;
    }

    public void setCanUrging(boolean canUrging) {
        this.canUrging = canUrging;
    }

    public boolean isOffice() {
        return this.office;
    }

    public void setOffice(boolean office) {
        this.office = office;
    }
}

