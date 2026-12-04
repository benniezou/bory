
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class FlowBasicInfo
implements Serializable {
    private String requestId;
    private String workflowId;
    private String workflowType;
    private String userId;
    private String userIdentityId;
    private String creatorMasterId;
    private String startNodeId;
    private String createDateTime;
    private String status;
    private String requestName;
    private String requestNameHtml;
    private String lastOperator;
    private String lastOperatorIdentityId;
    private Integer lastOperatorType;
    private String lastOperateDateTime;
    private String requestLevel;
    private String requestMark;
    private Integer secLevel;
    private String secValidity;
    private FlowStatus flowStatus;
    private List<CurrentNode> currentNodeList;
    private String lastNodeId;
    private String lastNodeType;
    private String finishDateTime;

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

    public String getRequestMark() {
        return this.requestMark;
    }

    public void setRequestMark(String requestMark) {
        this.requestMark = requestMark;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public String getSecValidity() {
        return this.secValidity;
    }

    public void setSecValidity(String secValidity) {
        this.secValidity = secValidity;
    }

    public FlowStatus getFlowStatus() {
        return this.flowStatus;
    }

    public void setFlowStatus(FlowStatus flowStatus) {
        this.flowStatus = flowStatus;
    }

    public List<CurrentNode> getCurrentNodeList() {
        return this.currentNodeList;
    }

    public void setCurrentNodeList(List<CurrentNode> currentNodeList) {
        this.currentNodeList = currentNodeList;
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

    public String getFinishDateTime() {
        return this.finishDateTime;
    }

    public void setFinishDateTime(String finishDateTime) {
        this.finishDateTime = finishDateTime;
    }
}

