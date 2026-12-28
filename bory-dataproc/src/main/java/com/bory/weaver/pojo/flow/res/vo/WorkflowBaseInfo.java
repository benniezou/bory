
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class WorkflowBaseInfo
implements Serializable {
    private String requestId;
    private String workflowId;
    private String workflowType;
    private String workflowName;
    private String userId;
    private String userIdentityId;
    private String creatorMasterId;
    private String startNodeId;
    private String createDateTime;
    private String lastNodeId;
    private String lastNodeType;
    private String status;
    private String requestName;
    private String requestNameHtml;
    private String requestNameTitle;
    private String lastOperator;
    private String lastOperatorIdentityId;
    private Integer lastOperatorType;
    private String lastOperateDateTime;
    private String requestLevel;
    private Integer secLevel;
    private FlowStatus flowStatus;
    private String dataSrc;
    private String lastCommentTime;
    private String triggerSource;
    private Integer module;
    private String moduleDataId;
    private Integer deletePreStatus;
    private String creater;
    private Integer printFlag;
    private String creatorMasterDeptId;
    private String creatorMasterSubcomId;
    private String creatorMasterJobId;
    private boolean test;
    private List<CurrentNode> currentNodeList;

    public String getWorkflowName() {
        return this.workflowName;
    }

    public void setWorkflowName(String workflowName) {
        this.workflowName = workflowName;
    }

    public List<CurrentNode> getCurrentNodeList() {
        return this.currentNodeList;
    }

    public void setCurrentNodeList(List<CurrentNode> currentNodeList) {
        this.currentNodeList = currentNodeList;
    }

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public String getWorkflowType() {
        return this.workflowType;
    }

    public void setWorkflowType(String workflowType) {
        this.workflowType = workflowType;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserIdentityId() {
        return this.userIdentityId;
    }

    public void setUserIdentityId(String userIdentityId) {
        this.userIdentityId = userIdentityId;
    }

    public String getCreatorMasterId() {
        return this.creatorMasterId;
    }

    public void setCreatorMasterId(String creatorMasterId) {
        this.creatorMasterId = creatorMasterId;
    }

    public String getStartNodeId() {
        return this.startNodeId;
    }

    public void setStartNodeId(String startNodeId) {
        this.startNodeId = startNodeId;
    }

    public String getCreateDateTime() {
        return this.createDateTime;
    }

    public void setCreateDateTime(String createDateTime) {
        this.createDateTime = createDateTime;
    }

    public String getLastNodeId() {
        return this.lastNodeId;
    }

    public void setLastNodeId(String lastNodeId) {
        this.lastNodeId = lastNodeId;
    }

    public String getLastNodeType() {
        return this.lastNodeType;
    }

    public void setLastNodeType(String lastNodeType) {
        this.lastNodeType = lastNodeType;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRequestName() {
        return this.requestName;
    }

    public void setRequestName(String requestName) {
        this.requestName = requestName;
    }

    public String getRequestNameHtml() {
        return this.requestNameHtml;
    }

    public void setRequestNameHtml(String requestNameHtml) {
        this.requestNameHtml = requestNameHtml;
    }

    public String getRequestNameTitle() {
        return this.requestNameTitle;
    }

    public void setRequestNameTitle(String requestNameTitle) {
        this.requestNameTitle = requestNameTitle;
    }

    public String getLastOperator() {
        return this.lastOperator;
    }

    public void setLastOperator(String lastOperator) {
        this.lastOperator = lastOperator;
    }

    public String getLastOperatorIdentityId() {
        return this.lastOperatorIdentityId;
    }

    public void setLastOperatorIdentityId(String lastOperatorIdentityId) {
        this.lastOperatorIdentityId = lastOperatorIdentityId;
    }

    public Integer getLastOperatorType() {
        return this.lastOperatorType;
    }

    public void setLastOperatorType(Integer lastOperatorType) {
        this.lastOperatorType = lastOperatorType;
    }

    public String getLastOperateDateTime() {
        return this.lastOperateDateTime;
    }

    public void setLastOperateDateTime(String lastOperateDateTime) {
        this.lastOperateDateTime = lastOperateDateTime;
    }

    public String getRequestLevel() {
        return this.requestLevel;
    }

    public void setRequestLevel(String requestLevel) {
        this.requestLevel = requestLevel;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public FlowStatus getFlowStatus() {
        return this.flowStatus;
    }

    public void setFlowStatus(FlowStatus flowStatus) {
        this.flowStatus = flowStatus;
    }

    public String getDataSrc() {
        return this.dataSrc;
    }

    public void setDataSrc(String dataSrc) {
        this.dataSrc = dataSrc;
    }

    public String getLastCommentTime() {
        return this.lastCommentTime;
    }

    public void setLastCommentTime(String lastCommentTime) {
        this.lastCommentTime = lastCommentTime;
    }

    public String getTriggerSource() {
        return this.triggerSource;
    }

    public void setTriggerSource(String triggerSource) {
        this.triggerSource = triggerSource;
    }

    public Integer getModule() {
        return this.module;
    }

    public void setModule(Integer module) {
        this.module = module;
    }

    public String getModuleDataId() {
        return this.moduleDataId;
    }

    public void setModuleDataId(String moduleDataId) {
        this.moduleDataId = moduleDataId;
    }

    public Integer getDeletePreStatus() {
        return this.deletePreStatus;
    }

    public void setDeletePreStatus(Integer deletePreStatus) {
        this.deletePreStatus = deletePreStatus;
    }

    public String getCreater() {
        return this.creater;
    }

    public void setCreater(String creater) {
        this.creater = creater;
    }

    public Integer getPrintFlag() {
        return this.printFlag;
    }

    public void setPrintFlag(Integer printFlag) {
        this.printFlag = printFlag;
    }

    public String getCreatorMasterDeptId() {
        return this.creatorMasterDeptId;
    }

    public void setCreatorMasterDeptId(String creatorMasterDeptId) {
        this.creatorMasterDeptId = creatorMasterDeptId;
    }

    public String getCreatorMasterSubcomId() {
        return this.creatorMasterSubcomId;
    }

    public void setCreatorMasterSubcomId(String creatorMasterSubcomId) {
        this.creatorMasterSubcomId = creatorMasterSubcomId;
    }

    public String getCreatorMasterJobId() {
        return this.creatorMasterJobId;
    }

    public void setCreatorMasterJobId(String creatorMasterJobId) {
        this.creatorMasterJobId = creatorMasterJobId;
    }

    public boolean isTest() {
        return this.test;
    }

    public void setTest(boolean test) {
        this.test = test;
    }
}

