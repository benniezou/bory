
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class Document
implements Serializable {
    private String id;
    private String name;
    private String type;
    private boolean virtualFolderType;
    private String docCreateTime;
    private String docLastUpdateTime;
    private String docAuthorId;
    private String docAuthorName;
    private String docStatusName;
    private Integer countOfAttachment;
    private String docCreatorId;
    private String docCreatorName;
    private DocMetaData docMetadata;
    private Integer docNumber;
    private String folderPathName;
    private boolean canSubscribe;
    private String abstractText;
    private String coverPictureId;
    private String coverPictureUrl;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isVirtualFolderType() {
        return this.virtualFolderType;
    }

    public void setVirtualFolderType(boolean virtualFolderType) {
        this.virtualFolderType = virtualFolderType;
    }

    public String getDocCreateTime() {
        return this.docCreateTime;
    }

    public void setDocCreateTime(String docCreateTime) {
        this.docCreateTime = docCreateTime;
    }

    public String getDocLastUpdateTime() {
        return this.docLastUpdateTime;
    }

    public void setDocLastUpdateTime(String docLastUpdateTime) {
        this.docLastUpdateTime = docLastUpdateTime;
    }

    public String getDocAuthorId() {
        return this.docAuthorId;
    }

    public void setDocAuthorId(String docAuthorId) {
        this.docAuthorId = docAuthorId;
    }

    public String getDocAuthorName() {
        return this.docAuthorName;
    }

    public void setDocAuthorName(String docAuthorName) {
        this.docAuthorName = docAuthorName;
    }

    public String getDocStatusName() {
        return this.docStatusName;
    }

    public void setDocStatusName(String docStatusName) {
        this.docStatusName = docStatusName;
    }

    public Integer getCountOfAttachment() {
        return this.countOfAttachment;
    }

    public void setCountOfAttachment(Integer countOfAttachment) {
        this.countOfAttachment = countOfAttachment;
    }

    public String getDocCreatorId() {
        return this.docCreatorId;
    }

    public void setDocCreatorId(String docCreatorId) {
        this.docCreatorId = docCreatorId;
    }

    public String getDocCreatorName() {
        return this.docCreatorName;
    }

    public void setDocCreatorName(String docCreatorName) {
        this.docCreatorName = docCreatorName;
    }

    public DocMetaData getDocMetadata() {
        return this.docMetadata;
    }

    public void setDocMetadata(DocMetaData docMetadata) {
        this.docMetadata = docMetadata;
    }

    public Integer getDocNumber() {
        return this.docNumber;
    }

    public void setDocNumber(Integer docNumber) {
        this.docNumber = docNumber;
    }

    public String getFolderPathName() {
        return this.folderPathName;
    }

    public void setFolderPathName(String folderPathName) {
        this.folderPathName = folderPathName;
    }

    public boolean isCanSubscribe() {
        return this.canSubscribe;
    }

    public void setCanSubscribe(boolean canSubscribe) {
        this.canSubscribe = canSubscribe;
    }

    public String getAbstractText() {
        return this.abstractText;
    }

    public void setAbstractText(String abstractText) {
        this.abstractText = abstractText;
    }

    public String getCoverPictureId() {
        return this.coverPictureId;
    }

    public void setCoverPictureId(String coverPictureId) {
        this.coverPictureId = coverPictureId;
    }

    public String getCoverPictureUrl() {
        return this.coverPictureUrl;
    }

    public void setCoverPictureUrl(String coverPictureUrl) {
        this.coverPictureUrl = coverPictureUrl;
    }
}

