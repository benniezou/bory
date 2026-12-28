
package com.bory.weaver.pojo.file.params;

import java.io.File;
import java.io.Serializable;
import java.util.List;

public class FileVo
implements Serializable {
    private String accessToken;
    private String name;
    private File file;
    private Long userid;
    private boolean createDocument;
    private String fileId;
    private String folderId;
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
    private Long docId;
    private String docIds;
    private String definitieve;
    private String pageNo;
    private String pageSize;
    private String startDate;
    private String endDate;
    private String creatorId;
    private String module;
    private Long size;
    private Long lastModified;
    private boolean createDocContent;
    private Long MD5;
    private Long refId;
    private String base64;
    private List<Long> fileIdList;
    private String tenantKey;
    private boolean queryAll;
    private boolean auth;
    private List<Long> creatorIds;
    private Long startTime;
    private Long endTime;
    private String e9FileKey;

    public String getE9FileKey() {
        return this.e9FileKey;
    }

    public void setE9FileKey(String e9FileKey) {
        this.e9FileKey = e9FileKey;
    }

    public List<Long> getCreatorIds() {
        return this.creatorIds;
    }

    public void setCreatorIds(List<Long> creatorIds) {
        this.creatorIds = creatorIds;
    }

    public Long getStartTime() {
        return this.startTime;
    }

    public void setStartTime(Long startTime) {
        this.startTime = startTime;
    }

    public Long getEndTime() {
        return this.endTime;
    }

    public void setEndTime(Long endTime) {
        this.endTime = endTime;
    }

    public List<Long> getFileIdList() {
        return this.fileIdList;
    }

    public void setFileIdList(List<Long> fileIdList) {
        this.fileIdList = fileIdList;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public boolean isQueryAll() {
        return this.queryAll;
    }

    public void setQueryAll(boolean queryAll) {
        this.queryAll = queryAll;
    }

    public boolean isAuth() {
        return this.auth;
    }

    public void setAuth(boolean auth) {
        this.auth = auth;
    }

    public String getBase64() {
        return this.base64;
    }

    public void setBase64(String base64) {
        this.base64 = base64;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public Long getSize() {
        return this.size;
    }

    public void setSize(Long size) {
        this.size = size;
    }

    public Long getLastModified() {
        return this.lastModified;
    }

    public void setLastModified(Long lastModified) {
        this.lastModified = lastModified;
    }

    public boolean isCreateDocContent() {
        return this.createDocContent;
    }

    public void setCreateDocContent(boolean createDocContent) {
        this.createDocContent = createDocContent;
    }

    public Long getMD5() {
        return this.MD5;
    }

    public void setMD5(Long MD5) {
        this.MD5 = MD5;
    }

    public Long getRefId() {
        return this.refId;
    }

    public void setRefId(Long refId) {
        this.refId = refId;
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

    public String getStartDate() {
        return this.startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public String getCreatorId() {
        return this.creatorId;
    }

    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    public String getDocIds() {
        return this.docIds;
    }

    public void setDocIds(String docIds) {
        this.docIds = docIds;
    }

    public String getDefinitieve() {
        return this.definitieve;
    }

    public void setDefinitieve(String definitieve) {
        this.definitieve = definitieve;
    }

    public Long getDocId() {
        return this.docId;
    }

    public void setDocId(Long docId) {
        this.docId = docId;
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

    public FileVo() {
    }

    public FileVo(String accessToken, Long userid, String fileId) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.fileId = fileId;
    }

    public String getFolderId() {
        return this.folderId;
    }

    public void setFolderId(String folderId) {
        this.folderId = folderId;
    }

    public String getFileId() {
        return this.fileId;
    }

    public void setFileId(String fileId) {
        this.fileId = fileId;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public File getFile() {
        return this.file;
    }

    public void setFile(File file) {
        this.file = file;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public boolean isCreateDocument() {
        return this.createDocument;
    }

    public void setCreateDocument(boolean createDocument) {
        this.createDocument = createDocument;
    }
}

