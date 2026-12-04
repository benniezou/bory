
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocData
implements Serializable {
    private String id;
    private String name;
    private DocCreator creator;
    private Long createTime;
    private Long lastUpdateTime;
    private Long orderTime;
    private String module;
    private Integer commentCount;
    private String summary;
    private String type;
    private DocFile docFile;
    private Author author;
    private boolean deleted;
    private Integer docStatus;
    private String docStatusName;
    private String operateType;
    private Integer downloadCount;
    private Integer readCount;
    private Folder folder;
    private String contentType;
    private String contentMainType;
    private Integer praise;
    private boolean enPraise;
    private boolean watched;
    private boolean unread;
    private boolean newConment;
    private boolean monopoly;
    private String docFileModule;
    private boolean shareOut;
    private Integer hasNormalized;
    private String createType;
    private boolean hasAttachment;
    private Integer permission;
    private boolean deletePermission;
    private boolean downloadPermission;
    private boolean fromSearch;
    private boolean excludeAttach;
    private boolean withoutPermission;
    private boolean excludeDocumentSubscribeFlag;
    private boolean openClassifiedProtection;
    private boolean alreadySetToDoMatter;
    private boolean enableListViewPenetrateSubFolder;
    private Integer docCategory;
    private String topType;
    private Integer isHistory;
    private Integer versionNumber;
    private Integer versionNumberF;
    private String lastUpdatePerson;
    private boolean extendDefShare;
    private boolean useFastTable;
    private Integer sumScore;
    private Integer averageScore;
    private boolean customTop;
    private boolean noRight;
    private Integer praiseCount;
    private boolean praised;
    private Integer secLevel;
    private String secLevelValidity;
    private CompanyFolder companyFolder;
    private CompanyFolder privyFolder;
    private List<DocParticipant> participants;
    private String result;

    public String getResult() {
        return this.result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public CompanyFolder getPrivyFolder() {
        return this.privyFolder;
    }

    public void setPrivyFolder(CompanyFolder privyFolder) {
        this.privyFolder = privyFolder;
    }

    public Integer getPraiseCount() {
        return this.praiseCount;
    }

    public void setPraiseCount(Integer praiseCount) {
        this.praiseCount = praiseCount;
    }

    public boolean isPraised() {
        return this.praised;
    }

    public void setPraised(boolean praised) {
        this.praised = praised;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public String getSecLevelValidity() {
        return this.secLevelValidity;
    }

    public void setSecLevelValidity(String secLevelValidity) {
        this.secLevelValidity = secLevelValidity;
    }

    public CompanyFolder getCompanyFolder() {
        return this.companyFolder;
    }

    public void setCompanyFolder(CompanyFolder companyFolder) {
        this.companyFolder = companyFolder;
    }

    public List<DocParticipant> getParticipants() {
        return this.participants;
    }

    public void setParticipants(List<DocParticipant> participants) {
        this.participants = participants;
    }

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

    public DocCreator getCreator() {
        return this.creator;
    }

    public void setCreator(DocCreator creator) {
        this.creator = creator;
    }

    public Long getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(Long createTime) {
        this.createTime = createTime;
    }

    public Long getLastUpdateTime() {
        return this.lastUpdateTime;
    }

    public void setLastUpdateTime(Long lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }

    public Long getOrderTime() {
        return this.orderTime;
    }

    public void setOrderTime(Long orderTime) {
        this.orderTime = orderTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public Integer getCommentCount() {
        return this.commentCount;
    }

    public void setCommentCount(Integer commentCount) {
        this.commentCount = commentCount;
    }

    public String getSummary() {
        return this.summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public DocFile getDocFile() {
        return this.docFile;
    }

    public void setDocFile(DocFile docFile) {
        this.docFile = docFile;
    }

    public Author getAuthor() {
        return this.author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }

    public boolean isDeleted() {
        return this.deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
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

    public String getOperateType() {
        return this.operateType;
    }

    public void setOperateType(String operateType) {
        this.operateType = operateType;
    }

    public Integer getDownloadCount() {
        return this.downloadCount;
    }

    public void setDownloadCount(Integer downloadCount) {
        this.downloadCount = downloadCount;
    }

    public Integer getReadCount() {
        return this.readCount;
    }

    public void setReadCount(Integer readCount) {
        this.readCount = readCount;
    }

    public Folder getFolder() {
        return this.folder;
    }

    public void setFolder(Folder folder) {
        this.folder = folder;
    }

    public String getContentType() {
        return this.contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getContentMainType() {
        return this.contentMainType;
    }

    public void setContentMainType(String contentMainType) {
        this.contentMainType = contentMainType;
    }

    public Integer getPraise() {
        return this.praise;
    }

    public void setPraise(Integer praise) {
        this.praise = praise;
    }

    public boolean isEnPraise() {
        return this.enPraise;
    }

    public void setEnPraise(boolean enPraise) {
        this.enPraise = enPraise;
    }

    public boolean isWatched() {
        return this.watched;
    }

    public void setWatched(boolean watched) {
        this.watched = watched;
    }

    public boolean isUnread() {
        return this.unread;
    }

    public void setUnread(boolean unread) {
        this.unread = unread;
    }

    public boolean isNewConment() {
        return this.newConment;
    }

    public void setNewConment(boolean newConment) {
        this.newConment = newConment;
    }

    public boolean isMonopoly() {
        return this.monopoly;
    }

    public void setMonopoly(boolean monopoly) {
        this.monopoly = monopoly;
    }

    public String getDocFileModule() {
        return this.docFileModule;
    }

    public void setDocFileModule(String docFileModule) {
        this.docFileModule = docFileModule;
    }

    public boolean isShareOut() {
        return this.shareOut;
    }

    public void setShareOut(boolean shareOut) {
        this.shareOut = shareOut;
    }

    public Integer getHasNormalized() {
        return this.hasNormalized;
    }

    public void setHasNormalized(Integer hasNormalized) {
        this.hasNormalized = hasNormalized;
    }

    public String getCreateType() {
        return this.createType;
    }

    public void setCreateType(String createType) {
        this.createType = createType;
    }

    public boolean isHasAttachment() {
        return this.hasAttachment;
    }

    public void setHasAttachment(boolean hasAttachment) {
        this.hasAttachment = hasAttachment;
    }

    public Integer getPermission() {
        return this.permission;
    }

    public void setPermission(Integer permission) {
        this.permission = permission;
    }

    public boolean isDeletePermission() {
        return this.deletePermission;
    }

    public void setDeletePermission(boolean deletePermission) {
        this.deletePermission = deletePermission;
    }

    public boolean isDownloadPermission() {
        return this.downloadPermission;
    }

    public void setDownloadPermission(boolean downloadPermission) {
        this.downloadPermission = downloadPermission;
    }

    public boolean isFromSearch() {
        return this.fromSearch;
    }

    public void setFromSearch(boolean fromSearch) {
        this.fromSearch = fromSearch;
    }

    public boolean isExcludeAttach() {
        return this.excludeAttach;
    }

    public void setExcludeAttach(boolean excludeAttach) {
        this.excludeAttach = excludeAttach;
    }

    public boolean isWithoutPermission() {
        return this.withoutPermission;
    }

    public void setWithoutPermission(boolean withoutPermission) {
        this.withoutPermission = withoutPermission;
    }

    public boolean isExcludeDocumentSubscribeFlag() {
        return this.excludeDocumentSubscribeFlag;
    }

    public void setExcludeDocumentSubscribeFlag(boolean excludeDocumentSubscribeFlag) {
        this.excludeDocumentSubscribeFlag = excludeDocumentSubscribeFlag;
    }

    public boolean isOpenClassifiedProtection() {
        return this.openClassifiedProtection;
    }

    public void setOpenClassifiedProtection(boolean openClassifiedProtection) {
        this.openClassifiedProtection = openClassifiedProtection;
    }

    public boolean isAlreadySetToDoMatter() {
        return this.alreadySetToDoMatter;
    }

    public void setAlreadySetToDoMatter(boolean alreadySetToDoMatter) {
        this.alreadySetToDoMatter = alreadySetToDoMatter;
    }

    public boolean isEnableListViewPenetrateSubFolder() {
        return this.enableListViewPenetrateSubFolder;
    }

    public void setEnableListViewPenetrateSubFolder(boolean enableListViewPenetrateSubFolder) {
        this.enableListViewPenetrateSubFolder = enableListViewPenetrateSubFolder;
    }

    public Integer getDocCategory() {
        return this.docCategory;
    }

    public void setDocCategory(Integer docCategory) {
        this.docCategory = docCategory;
    }

    public String getTopType() {
        return this.topType;
    }

    public void setTopType(String topType) {
        this.topType = topType;
    }

    public Integer getIsHistory() {
        return this.isHistory;
    }

    public void setIsHistory(Integer isHistory) {
        this.isHistory = isHistory;
    }

    public Integer getVersionNumber() {
        return this.versionNumber;
    }

    public void setVersionNumber(Integer versionNumber) {
        this.versionNumber = versionNumber;
    }

    public Integer getVersionNumberF() {
        return this.versionNumberF;
    }

    public void setVersionNumberF(Integer versionNumberF) {
        this.versionNumberF = versionNumberF;
    }

    public String getLastUpdatePerson() {
        return this.lastUpdatePerson;
    }

    public void setLastUpdatePerson(String lastUpdatePerson) {
        this.lastUpdatePerson = lastUpdatePerson;
    }

    public boolean isExtendDefShare() {
        return this.extendDefShare;
    }

    public void setExtendDefShare(boolean extendDefShare) {
        this.extendDefShare = extendDefShare;
    }

    public boolean isUseFastTable() {
        return this.useFastTable;
    }

    public void setUseFastTable(boolean useFastTable) {
        this.useFastTable = useFastTable;
    }

    public Integer getSumScore() {
        return this.sumScore;
    }

    public void setSumScore(Integer sumScore) {
        this.sumScore = sumScore;
    }

    public Integer getAverageScore() {
        return this.averageScore;
    }

    public void setAverageScore(Integer averageScore) {
        this.averageScore = averageScore;
    }

    public boolean isCustomTop() {
        return this.customTop;
    }

    public void setCustomTop(boolean customTop) {
        this.customTop = customTop;
    }

    public boolean isNoRight() {
        return this.noRight;
    }

    public void setNoRight(boolean noRight) {
        this.noRight = noRight;
    }
}

