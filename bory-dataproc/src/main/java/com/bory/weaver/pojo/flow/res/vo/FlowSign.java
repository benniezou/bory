
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class FlowSign
implements Serializable {
    private String id;
    private String tenantKey;
    private Integer deleteType;
    private FlowCommentor commentor;
    private String targetId;
    private String targetName;
    private String content;
    private String originContent;
    private String addTime;
    private String module;
    private boolean privy;
    private String client;
    private String userData;
    private String commentType;
    private String stepName;
    private boolean external;
    private boolean merge;
    private boolean noCreateOattend;
    private boolean replyImMsgFlag;
    private String commentName;
    private boolean anonymous;
    private boolean disableMessage;
    private boolean hasMte;
    private String rootId;
    private boolean isInclude;
    private boolean hasRootId;
    private boolean hasChild;
    private Integer flowType;
    private boolean showComment;
    private boolean showVerificationLog;
    private String workflowId;
    private boolean enableComment;
    private String receivedPersonIds;
    private boolean receiveHasMore;
    private String nodeId;
    private String department;
    private String departmentName;
    private List<FlowUserDataMap> userDataMap;
    private String agentUserId;
    private boolean agent;
    private boolean edit;
    private boolean pushBlogMessage;
    private boolean flowLog;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public FlowCommentor getCommentor() {
        return this.commentor;
    }

    public void setCommentor(FlowCommentor commentor) {
        this.commentor = commentor;
    }

    public String getTargetId() {
        return this.targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getTargetName() {
        return this.targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getOriginContent() {
        return this.originContent;
    }

    public void setOriginContent(String originContent) {
        this.originContent = originContent;
    }

    public String getAddTime() {
        return this.addTime;
    }

    public void setAddTime(String addTime) {
        this.addTime = addTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public boolean isPrivy() {
        return this.privy;
    }

    public void setPrivy(boolean privy) {
        this.privy = privy;
    }

    public String getClient() {
        return this.client;
    }

    public void setClient(String client) {
        this.client = client;
    }

    public String getUserData() {
        return this.userData;
    }

    public void setUserData(String userData) {
        this.userData = userData;
    }

    public String getCommentType() {
        return this.commentType;
    }

    public void setCommentType(String commentType) {
        this.commentType = commentType;
    }

    public String getStepName() {
        return this.stepName;
    }

    public void setStepName(String stepName) {
        this.stepName = stepName;
    }

    public boolean isExternal() {
        return this.external;
    }

    public void setExternal(boolean external) {
        this.external = external;
    }

    public boolean isMerge() {
        return this.merge;
    }

    public void setMerge(boolean merge) {
        this.merge = merge;
    }

    public boolean isNoCreateOattend() {
        return this.noCreateOattend;
    }

    public void setNoCreateOattend(boolean noCreateOattend) {
        this.noCreateOattend = noCreateOattend;
    }

    public boolean isReplyImMsgFlag() {
        return this.replyImMsgFlag;
    }

    public void setReplyImMsgFlag(boolean replyImMsgFlag) {
        this.replyImMsgFlag = replyImMsgFlag;
    }

    public String getCommentName() {
        return this.commentName;
    }

    public void setCommentName(String commentName) {
        this.commentName = commentName;
    }

    public boolean isAnonymous() {
        return this.anonymous;
    }

    public void setAnonymous(boolean anonymous) {
        this.anonymous = anonymous;
    }

    public boolean isDisableMessage() {
        return this.disableMessage;
    }

    public void setDisableMessage(boolean disableMessage) {
        this.disableMessage = disableMessage;
    }

    public boolean isHasMte() {
        return this.hasMte;
    }

    public void setHasMte(boolean hasMte) {
        this.hasMte = hasMte;
    }

    public String getRootId() {
        return this.rootId;
    }

    public void setRootId(String rootId) {
        this.rootId = rootId;
    }

    public boolean getIsInclude() {
        return this.isInclude;
    }

    public void setIsInclude(boolean include) {
        this.isInclude = include;
    }

    public boolean isHasRootId() {
        return this.hasRootId;
    }

    public void setHasRootId(boolean hasRootId) {
        this.hasRootId = hasRootId;
    }

    public boolean isHasChild() {
        return this.hasChild;
    }

    public void setHasChild(boolean hasChild) {
        this.hasChild = hasChild;
    }

    public Integer getFlowType() {
        return this.flowType;
    }

    public void setFlowType(Integer flowType) {
        this.flowType = flowType;
    }

    public boolean isShowComment() {
        return this.showComment;
    }

    public void setShowComment(boolean showComment) {
        this.showComment = showComment;
    }

    public boolean isShowVerificationLog() {
        return this.showVerificationLog;
    }

    public void setShowVerificationLog(boolean showVerificationLog) {
        this.showVerificationLog = showVerificationLog;
    }

    public String getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public boolean isEnableComment() {
        return this.enableComment;
    }

    public void setEnableComment(boolean enableComment) {
        this.enableComment = enableComment;
    }

    public String getReceivedPersonIds() {
        return this.receivedPersonIds;
    }

    public void setReceivedPersonIds(String receivedPersonIds) {
        this.receivedPersonIds = receivedPersonIds;
    }

    public boolean isReceiveHasMore() {
        return this.receiveHasMore;
    }

    public void setReceiveHasMore(boolean receiveHasMore) {
        this.receiveHasMore = receiveHasMore;
    }

    public String getNodeId() {
        return this.nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public String getDepartment() {
        return this.department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getDepartmentName() {
        return this.departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public List<FlowUserDataMap> getUserDataMap() {
        return this.userDataMap;
    }

    public void setUserDataMap(List<FlowUserDataMap> userDataMap) {
        this.userDataMap = userDataMap;
    }

    public String getAgentUserId() {
        return this.agentUserId;
    }

    public void setAgentUserId(String agentUserId) {
        this.agentUserId = agentUserId;
    }

    public boolean isAgent() {
        return this.agent;
    }

    public void setAgent(boolean agent) {
        this.agent = agent;
    }

    public boolean isEdit() {
        return this.edit;
    }

    public void setEdit(boolean edit) {
        this.edit = edit;
    }

    public boolean isPushBlogMessage() {
        return this.pushBlogMessage;
    }

    public void setPushBlogMessage(boolean pushBlogMessage) {
        this.pushBlogMessage = pushBlogMessage;
    }

    public boolean isFlowLog() {
        return this.flowLog;
    }

    public void setFlowLog(boolean flowLog) {
        this.flowLog = flowLog;
    }
}

