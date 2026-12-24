
package com.bory.weaver.pojo.file.params;

import java.io.Serializable;
import java.util.List;

public class DocVo
implements Serializable {
    private String accessToken;
    private String userid;
    private String folderId;
    private String name;
    private String virtualFolderIds;
    private String content;
    private String contentType;
    private String folderType;
    private String attIds;
    private String tags;
    private String secLevel;
    private String validity;
    private String formData;
    private String customFormData;
    private String operateType;
    private List<DocCondition> conditions;
    private String keywords;
    private DocFolder folder;
    private Document document;
    private String targetId;
    private String docId;
    private String queryReadStatus;
    private DocOrder order;
    private String pageNo;
    private String pageSize;
    private boolean queryAbstractText;
    private boolean queryCoverPicture;
    private String type;
    private String module;
    private String moduleId;

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getModuleId() {
        return this.moduleId;
    }

    public void setModuleId(String moduleId) {
        this.moduleId = moduleId;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isQueryAbstractText() {
        return this.queryAbstractText;
    }

    public void setQueryAbstractText(boolean queryAbstractText) {
        this.queryAbstractText = queryAbstractText;
    }

    public boolean isQueryCoverPicture() {
        return this.queryCoverPicture;
    }

    public void setQueryCoverPicture(boolean queryCoverPicture) {
        this.queryCoverPicture = queryCoverPicture;
    }

    public String getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(String pageNo) {
        this.pageNo = pageNo;
    }

    public String getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }

    public String getQueryReadStatus() {
        return this.queryReadStatus;
    }

    public void setQueryReadStatus(String queryReadStatus) {
        this.queryReadStatus = queryReadStatus;
    }

    public DocOrder getOrder() {
        return this.order;
    }

    public void setOrder(DocOrder order) {
        this.order = order;
    }

    public String getDocId() {
        return this.docId;
    }

    public void setDocId(String docId) {
        this.docId = docId;
    }

    public String getTargetId() {
        return this.targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public Document getDocument() {
        return this.document;
    }

    public void setDocument(Document document) {
        this.document = document;
    }

    public List<DocCondition> getConditions() {
        return this.conditions;
    }

    public void setConditions(List<DocCondition> conditions) {
        this.conditions = conditions;
    }

    public String getKeywords() {
        return this.keywords;
    }

    public void setKeywords(String keywords) {
        this.keywords = keywords;
    }

    public DocFolder getFolder() {
        return this.folder;
    }

    public void setFolder(DocFolder folder) {
        this.folder = folder;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getUserid() {
        return this.userid;
    }

    public void setUserid(String userid) {
        this.userid = userid;
    }

    public String getFolderId() {
        return this.folderId;
    }

    public void setFolderId(String folderId) {
        this.folderId = folderId;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVirtualFolderIds() {
        return this.virtualFolderIds;
    }

    public void setVirtualFolderIds(String virtualFolderIds) {
        this.virtualFolderIds = virtualFolderIds;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContentType() {
        return this.contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getFolderType() {
        return this.folderType;
    }

    public void setFolderType(String folderType) {
        this.folderType = folderType;
    }

    public String getAttIds() {
        return this.attIds;
    }

    public void setAttIds(String attIds) {
        this.attIds = attIds;
    }

    public String getTags() {
        return this.tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(String secLevel) {
        this.secLevel = secLevel;
    }

    public String getValidity() {
        return this.validity;
    }

    public void setValidity(String validity) {
        this.validity = validity;
    }

    public String getFormData() {
        return this.formData;
    }

    public void setFormData(String formData) {
        this.formData = formData;
    }

    public String getCustomFormData() {
        return this.customFormData;
    }

    public void setCustomFormData(String customFormData) {
        this.customFormData = customFormData;
    }

    public String getOperateType() {
        return this.operateType;
    }

    public void setOperateType(String operateType) {
        this.operateType = operateType;
    }
}

