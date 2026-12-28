
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class WorkFlowRequestLog
implements Serializable {
    private Long id;
    private Long requestId;
    private Long workflowId;
    private Long nodeId;
    private Long commentId;
    private String logType;
    private Long userId;
    private Integer isAgent;
    private Long beAgentUserId;
    private Integer usertype;
    private String operateDatetime;
    private Long operatorDept;
    private String operatorSub;
    private String operatorJob;
    private Integer showOrder;
    private String remark;
    private Integer clientType;
    private String receivedPersons;
    private String receivedPersonIds;
    private String allReceivedPersonIds;
    private String userName;
    private String deptName;
    private String customBtnId;
    private Integer needWfBack;
    private Long creator;
    private Integer operateRound;
    private String flowTime;
    private String receiveDateTime;
    private boolean agent;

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

    public Long getCommentId() {
        return this.commentId;
    }

    public void setCommentId(Long commentId) {
        this.commentId = commentId;
    }

    public String getLogType() {
        return this.logType;
    }

    public void setLogType(String logType) {
        this.logType = logType;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Integer getIsAgent() {
        return this.isAgent;
    }

    public void setIsAgent(Integer isAgent) {
        this.isAgent = isAgent;
    }

    public Long getBeAgentUserId() {
        return this.beAgentUserId;
    }

    public void setBeAgentUserId(Long beAgentUserId) {
        this.beAgentUserId = beAgentUserId;
    }

    public Integer getUsertype() {
        return this.usertype;
    }

    public void setUsertype(Integer usertype) {
        this.usertype = usertype;
    }

    public String getOperateDatetime() {
        return this.operateDatetime;
    }

    public void setOperateDatetime(String operateDatetime) {
        this.operateDatetime = operateDatetime;
    }

    public Long getOperatorDept() {
        return this.operatorDept;
    }

    public void setOperatorDept(Long operatorDept) {
        this.operatorDept = operatorDept;
    }

    public String getOperatorSub() {
        return this.operatorSub;
    }

    public void setOperatorSub(String operatorSub) {
        this.operatorSub = operatorSub;
    }

    public String getOperatorJob() {
        return this.operatorJob;
    }

    public void setOperatorJob(String operatorJob) {
        this.operatorJob = operatorJob;
    }

    public Integer getShowOrder() {
        return this.showOrder;
    }

    public void setShowOrder(Integer showOrder) {
        this.showOrder = showOrder;
    }

    public String getRemark() {
        return this.remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getClientType() {
        return this.clientType;
    }

    public void setClientType(Integer clientType) {
        this.clientType = clientType;
    }

    public String getReceivedPersons() {
        return this.receivedPersons;
    }

    public void setReceivedPersons(String receivedPersons) {
        this.receivedPersons = receivedPersons;
    }

    public String getReceivedPersonIds() {
        return this.receivedPersonIds;
    }

    public void setReceivedPersonIds(String receivedPersonIds) {
        this.receivedPersonIds = receivedPersonIds;
    }

    public String getAllReceivedPersonIds() {
        return this.allReceivedPersonIds;
    }

    public void setAllReceivedPersonIds(String allReceivedPersonIds) {
        this.allReceivedPersonIds = allReceivedPersonIds;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getDeptName() {
        return this.deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }

    public String getCustomBtnId() {
        return this.customBtnId;
    }

    public void setCustomBtnId(String customBtnId) {
        this.customBtnId = customBtnId;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public String getFlowTime() {
        return this.flowTime;
    }

    public void setFlowTime(String flowTime) {
        this.flowTime = flowTime;
    }

    public Integer getNeedWfBack() {
        return this.needWfBack;
    }

    public void setNeedWfBack(Integer needWfBack) {
        this.needWfBack = needWfBack;
    }

    public Integer getOperateRound() {
        return this.operateRound;
    }

    public void setOperateRound(Integer operateRound) {
        this.operateRound = operateRound;
    }

    public String getReceiveDateTime() {
        return this.receiveDateTime;
    }

    public void setReceiveDateTime(String receiveDateTime) {
        this.receiveDateTime = receiveDateTime;
    }

    public boolean isAgent() {
        return this.agent;
    }

    public void setAgent(boolean agent) {
        this.agent = agent;
    }
}

