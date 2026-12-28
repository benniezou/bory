
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowPath
implements Serializable {
    private Long id;
    private Long requestId;
    private Long workflowType;
    private Long workflowId;
    private Long nodeId;
    private String nodeType;
    private String nodeAttr;
    private Long userId;
    private Long userIdentityId;
    private Integer userType;
    private Integer showOrder;
    private Long beAgentOperateId;
    private Long beAgentUserId;
    private Long beAgentUserIdentityId;
    private Integer beAgentUserType;
    private Long agentCid;
    private Long agentUserId;
    private Integer agentUserType;
    private Long formOperateLogId;
    private Integer secLevel;
    private Long agentFormOperateLogId;
    private String receiveDatetime;
    private Long arrivalRoundId;
    private Long optGroupId;
    private Long optGroupDetailId;
    private String signOrder;
    private Long signGroup;
    private Integer isProcessed;
    private Integer needWfBack;
    private Integer isProcessing;
    private Long processUser;
    private Long processUserIdentityId;
    private Integer isBeReject;
    private String isRemark;
    private String preIsRemark;
    private String firstViewDatetime;
    private boolean supervisionStatus;
    private Long requestLogId;
    private String forwardRight;
    private Integer isReplyNotice;
    private String operateRound;
    private Integer forkMark;
    private Integer branchMark;
    private Long addByUserId;
    private String userSource;
    private Long sourceUserId;
    private Long sourceUserIdentityId;
    private Long beAgentAddByUserId;
    private Long beAgentAddByUserIdentityId;
    private Long creator;
    private Integer deleteType;
    private String tenantKey;
    private boolean canUpdate;
    private Integer nodeOrder;
    private String superCircle;
    private String datasrc;
    private Long onebyoneHrmId;
    private Long detailGroupId;
    private boolean beReject;
    private boolean replyNotice;
    private boolean nextSuperCircle;
    private boolean processing;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getRequestId() {
        return this.requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public Long getWorkflowType() {
        return this.workflowType;
    }

    public void setWorkflowType(Long workflowType) {
        this.workflowType = workflowType;
    }

    public Long getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(Long workflowId) {
        this.workflowId = workflowId;
    }

    public Long getNodeId() {
        return this.nodeId;
    }

    public void setNodeId(Long nodeId) {
        this.nodeId = nodeId;
    }

    public String getNodeType() {
        return this.nodeType;
    }

    public void setNodeType(String nodeType) {
        this.nodeType = nodeType;
    }

    public String getNodeAttr() {
        return this.nodeAttr;
    }

    public void setNodeAttr(String nodeAttr) {
        this.nodeAttr = nodeAttr;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getUserIdentityId() {
        return this.userIdentityId;
    }

    public void setUserIdentityId(Long userIdentityId) {
        this.userIdentityId = userIdentityId;
    }

    public Integer getUserType() {
        return this.userType;
    }

    public void setUserType(Integer userType) {
        this.userType = userType;
    }

    public Integer getShowOrder() {
        return this.showOrder;
    }

    public void setShowOrder(Integer showOrder) {
        this.showOrder = showOrder;
    }

    public Long getBeAgentOperateId() {
        return this.beAgentOperateId;
    }

    public void setBeAgentOperateId(Long beAgentOperateId) {
        this.beAgentOperateId = beAgentOperateId;
    }

    public Long getBeAgentUserId() {
        return this.beAgentUserId;
    }

    public void setBeAgentUserId(Long beAgentUserId) {
        this.beAgentUserId = beAgentUserId;
    }

    public Long getBeAgentUserIdentityId() {
        return this.beAgentUserIdentityId;
    }

    public void setBeAgentUserIdentityId(Long beAgentUserIdentityId) {
        this.beAgentUserIdentityId = beAgentUserIdentityId;
    }

    public Integer getBeAgentUserType() {
        return this.beAgentUserType;
    }

    public void setBeAgentUserType(Integer beAgentUserType) {
        this.beAgentUserType = beAgentUserType;
    }

    public Long getAgentCid() {
        return this.agentCid;
    }

    public void setAgentCid(Long agentCid) {
        this.agentCid = agentCid;
    }

    public Long getAgentUserId() {
        return this.agentUserId;
    }

    public void setAgentUserId(Long agentUserId) {
        this.agentUserId = agentUserId;
    }

    public Integer getAgentUserType() {
        return this.agentUserType;
    }

    public void setAgentUserType(Integer agentUserType) {
        this.agentUserType = agentUserType;
    }

    public Long getFormOperateLogId() {
        return this.formOperateLogId;
    }

    public void setFormOperateLogId(Long formOperateLogId) {
        this.formOperateLogId = formOperateLogId;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public Long getAgentFormOperateLogId() {
        return this.agentFormOperateLogId;
    }

    public void setAgentFormOperateLogId(Long agentFormOperateLogId) {
        this.agentFormOperateLogId = agentFormOperateLogId;
    }

    public String getReceiveDatetime() {
        return this.receiveDatetime;
    }

    public void setReceiveDatetime(String receiveDatetime) {
        this.receiveDatetime = receiveDatetime;
    }

    public Long getArrivalRoundId() {
        return this.arrivalRoundId;
    }

    public void setArrivalRoundId(Long arrivalRoundId) {
        this.arrivalRoundId = arrivalRoundId;
    }

    public Long getOptGroupId() {
        return this.optGroupId;
    }

    public void setOptGroupId(Long optGroupId) {
        this.optGroupId = optGroupId;
    }

    public Long getOptGroupDetailId() {
        return this.optGroupDetailId;
    }

    public void setOptGroupDetailId(Long optGroupDetailId) {
        this.optGroupDetailId = optGroupDetailId;
    }

    public String getSignOrder() {
        return this.signOrder;
    }

    public void setSignOrder(String signOrder) {
        this.signOrder = signOrder;
    }

    public Long getSignGroup() {
        return this.signGroup;
    }

    public void setSignGroup(Long signGroup) {
        this.signGroup = signGroup;
    }

    public Integer getIsProcessed() {
        return this.isProcessed;
    }

    public void setIsProcessed(Integer isProcessed) {
        this.isProcessed = isProcessed;
    }

    public Integer getNeedWfBack() {
        return this.needWfBack;
    }

    public void setNeedWfBack(Integer needWfBack) {
        this.needWfBack = needWfBack;
    }

    public Integer getIsProcessing() {
        return this.isProcessing;
    }

    public void setIsProcessing(Integer isProcessing) {
        this.isProcessing = isProcessing;
    }

    public Long getProcessUser() {
        return this.processUser;
    }

    public void setProcessUser(Long processUser) {
        this.processUser = processUser;
    }

    public Long getProcessUserIdentityId() {
        return this.processUserIdentityId;
    }

    public void setProcessUserIdentityId(Long processUserIdentityId) {
        this.processUserIdentityId = processUserIdentityId;
    }

    public Integer getIsBeReject() {
        return this.isBeReject;
    }

    public void setIsBeReject(Integer isBeReject) {
        this.isBeReject = isBeReject;
    }

    public String getIsRemark() {
        return this.isRemark;
    }

    public void setIsRemark(String isRemark) {
        this.isRemark = isRemark;
    }

    public String getPreIsRemark() {
        return this.preIsRemark;
    }

    public void setPreIsRemark(String preIsRemark) {
        this.preIsRemark = preIsRemark;
    }

    public String getFirstViewDatetime() {
        return this.firstViewDatetime;
    }

    public void setFirstViewDatetime(String firstViewDatetime) {
        this.firstViewDatetime = firstViewDatetime;
    }

    public boolean isSupervisionStatus() {
        return this.supervisionStatus;
    }

    public void setSupervisionStatus(boolean supervisionStatus) {
        this.supervisionStatus = supervisionStatus;
    }

    public Long getRequestLogId() {
        return this.requestLogId;
    }

    public void setRequestLogId(Long requestLogId) {
        this.requestLogId = requestLogId;
    }

    public String getForwardRight() {
        return this.forwardRight;
    }

    public void setForwardRight(String forwardRight) {
        this.forwardRight = forwardRight;
    }

    public Integer getIsReplyNotice() {
        return this.isReplyNotice;
    }

    public void setIsReplyNotice(Integer isReplyNotice) {
        this.isReplyNotice = isReplyNotice;
    }

    public String getOperateRound() {
        return this.operateRound;
    }

    public void setOperateRound(String operateRound) {
        this.operateRound = operateRound;
    }

    public Integer getForkMark() {
        return this.forkMark;
    }

    public void setForkMark(Integer forkMark) {
        this.forkMark = forkMark;
    }

    public Integer getBranchMark() {
        return this.branchMark;
    }

    public void setBranchMark(Integer branchMark) {
        this.branchMark = branchMark;
    }

    public Long getAddByUserId() {
        return this.addByUserId;
    }

    public void setAddByUserId(Long addByUserId) {
        this.addByUserId = addByUserId;
    }

    public String getUserSource() {
        return this.userSource;
    }

    public void setUserSource(String userSource) {
        this.userSource = userSource;
    }

    public Long getSourceUserId() {
        return this.sourceUserId;
    }

    public void setSourceUserId(Long sourceUserId) {
        this.sourceUserId = sourceUserId;
    }

    public Long getSourceUserIdentityId() {
        return this.sourceUserIdentityId;
    }

    public void setSourceUserIdentityId(Long sourceUserIdentityId) {
        this.sourceUserIdentityId = sourceUserIdentityId;
    }

    public Long getBeAgentAddByUserId() {
        return this.beAgentAddByUserId;
    }

    public void setBeAgentAddByUserId(Long beAgentAddByUserId) {
        this.beAgentAddByUserId = beAgentAddByUserId;
    }

    public Long getBeAgentAddByUserIdentityId() {
        return this.beAgentAddByUserIdentityId;
    }

    public void setBeAgentAddByUserIdentityId(Long beAgentAddByUserIdentityId) {
        this.beAgentAddByUserIdentityId = beAgentAddByUserIdentityId;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public boolean isCanUpdate() {
        return this.canUpdate;
    }

    public void setCanUpdate(boolean canUpdate) {
        this.canUpdate = canUpdate;
    }

    public Integer getNodeOrder() {
        return this.nodeOrder;
    }

    public void setNodeOrder(Integer nodeOrder) {
        this.nodeOrder = nodeOrder;
    }

    public String getSuperCircle() {
        return this.superCircle;
    }

    public void setSuperCircle(String superCircle) {
        this.superCircle = superCircle;
    }

    public String getDatasrc() {
        return this.datasrc;
    }

    public void setDatasrc(String datasrc) {
        this.datasrc = datasrc;
    }

    public Long getOnebyoneHrmId() {
        return this.onebyoneHrmId;
    }

    public void setOnebyoneHrmId(Long onebyoneHrmId) {
        this.onebyoneHrmId = onebyoneHrmId;
    }

    public Long getDetailGroupId() {
        return this.detailGroupId;
    }

    public void setDetailGroupId(Long detailGroupId) {
        this.detailGroupId = detailGroupId;
    }

    public boolean isBeReject() {
        return this.beReject;
    }

    public void setBeReject(boolean beReject) {
        this.beReject = beReject;
    }

    public boolean isReplyNotice() {
        return this.replyNotice;
    }

    public void setReplyNotice(boolean replyNotice) {
        this.replyNotice = replyNotice;
    }

    public boolean isNextSuperCircle() {
        return this.nextSuperCircle;
    }

    public void setNextSuperCircle(boolean nextSuperCircle) {
        this.nextSuperCircle = nextSuperCircle;
    }

    public boolean isProcessing() {
        return this.processing;
    }

    public void setProcessing(boolean processing) {
        this.processing = processing;
    }

    public String toString() {
        return "FlowPath{id=" + this.id + ", requestId=" + this.requestId + ", workflowType=" + this.workflowType + ", workflowId=" + this.workflowId + ", nodeId=" + this.nodeId + ", nodeType='" + this.nodeType + '\'' + ", nodeAttr='" + this.nodeAttr + '\'' + ", userId=" + this.userId + ", userIdentityId=" + this.userIdentityId + ", userType=" + this.userType + ", showOrder=" + this.showOrder + ", beAgentOperateId=" + this.beAgentOperateId + ", beAgentUserId=" + this.beAgentUserId + ", beAgentUserIdentityId=" + this.beAgentUserIdentityId + ", beAgentUserType=" + this.beAgentUserType + ", agentCid=" + this.agentCid + ", agentUserId=" + this.agentUserId + ", agentUserType=" + this.agentUserType + ", formOperateLogId=" + this.formOperateLogId + ", secLevel=" + this.secLevel + ", agentFormOperateLogId=" + this.agentFormOperateLogId + ", receiveDatetime='" + this.receiveDatetime + '\'' + ", arrivalRoundId=" + this.arrivalRoundId + ", optGroupId=" + this.optGroupId + ", optGroupDetailId=" + this.optGroupDetailId + ", signOrder='" + this.signOrder + '\'' + ", signGroup=" + this.signGroup + ", isProcessed=" + this.isProcessed + ", needWfBack=" + this.needWfBack + ", isProcessing=" + this.isProcessing + ", processUser=" + this.processUser + ", processUserIdentityId=" + this.processUserIdentityId + ", isBeReject=" + this.isBeReject + ", isRemark='" + this.isRemark + '\'' + ", preIsRemark='" + this.preIsRemark + '\'' + ", firstViewDatetime='" + this.firstViewDatetime + '\'' + ", supervisionStatus=" + this.supervisionStatus + ", requestLogId=" + this.requestLogId + ", forwardRight='" + this.forwardRight + '\'' + ", isReplyNotice=" + this.isReplyNotice + ", operateRound=" + this.operateRound + ", forkMark=" + this.forkMark + ", branchMark=" + this.branchMark + ", addByUserId=" + this.addByUserId + ", userSource='" + this.userSource + '\'' + ", sourceUserId=" + this.sourceUserId + ", sourceUserIdentityId=" + this.sourceUserIdentityId + ", beAgentAddByUserId=" + this.beAgentAddByUserId + ", beAgentAddByUserIdentityId=" + this.beAgentAddByUserIdentityId + ", creator=" + this.creator + ", deleteType=" + this.deleteType + ", tenantKey='" + this.tenantKey + '\'' + ", canUpdate=" + this.canUpdate + ", nodeOrder=" + this.nodeOrder + ", superCircle=" + this.superCircle + ", datasrc=" + this.datasrc + ", onebyoneHrmId=" + this.onebyoneHrmId + ", detailGroupId=" + this.detailGroupId + ", beReject=" + this.beReject + ", replyNotice=" + this.replyNotice + ", nextSuperCircle=" + this.nextSuperCircle + ", processing=" + this.processing + '}';
    }
}

