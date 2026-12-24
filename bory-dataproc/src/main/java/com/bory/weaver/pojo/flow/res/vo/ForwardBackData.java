
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class ForwardBackData
implements Serializable {
    private String id;
    private String requestId;
    private String operateId;
    private String targetCId;
    private String userId;
    private String operateBeAgentUserId;
    private String targetUserId;
    private String receiveBeAgentUserId;
    private String nodeId;
    private String requestLogId;
    private String receiveAgentCid;
    private String receiveAgentUserId;
    private String nodeName;
    private String operateUser;
    private String receiveUser;
    private String operateDate;
    private Integer operateBatchBackCount;
    private String formOperateLogId;
    private String targetUserName;
    private String operateDateTime;
    private String count;
    private String batchId;
    private String userName;
    private String name;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTargetUserName() {
        return this.targetUserName;
    }

    public void setTargetUserName(String targetUserName) {
        this.targetUserName = targetUserName;
    }

    public String getOperateDateTime() {
        return this.operateDateTime;
    }

    public void setOperateDateTime(String operateDateTime) {
        this.operateDateTime = operateDateTime;
    }

    public String getCount() {
        return this.count;
    }

    public void setCount(String count) {
        this.count = count;
    }

    public String getBatchId() {
        return this.batchId;
    }

    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getOperateId() {
        return this.operateId;
    }

    public void setOperateId(String operateId) {
        this.operateId = operateId;
    }

    public String getTargetCId() {
        return this.targetCId;
    }

    public void setTargetCId(String targetCId) {
        this.targetCId = targetCId;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getOperateBeAgentUserId() {
        return this.operateBeAgentUserId;
    }

    public void setOperateBeAgentUserId(String operateBeAgentUserId) {
        this.operateBeAgentUserId = operateBeAgentUserId;
    }

    public String getTargetUserId() {
        return this.targetUserId;
    }

    public void setTargetUserId(String targetUserId) {
        this.targetUserId = targetUserId;
    }

    public String getReceiveBeAgentUserId() {
        return this.receiveBeAgentUserId;
    }

    public void setReceiveBeAgentUserId(String receiveBeAgentUserId) {
        this.receiveBeAgentUserId = receiveBeAgentUserId;
    }

    public String getNodeId() {
        return this.nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public String getRequestLogId() {
        return this.requestLogId;
    }

    public void setRequestLogId(String requestLogId) {
        this.requestLogId = requestLogId;
    }

    public String getReceiveAgentCid() {
        return this.receiveAgentCid;
    }

    public void setReceiveAgentCid(String receiveAgentCid) {
        this.receiveAgentCid = receiveAgentCid;
    }

    public String getReceiveAgentUserId() {
        return this.receiveAgentUserId;
    }

    public void setReceiveAgentUserId(String receiveAgentUserId) {
        this.receiveAgentUserId = receiveAgentUserId;
    }

    public String getNodeName() {
        return this.nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getOperateUser() {
        return this.operateUser;
    }

    public void setOperateUser(String operateUser) {
        this.operateUser = operateUser;
    }

    public String getReceiveUser() {
        return this.receiveUser;
    }

    public void setReceiveUser(String receiveUser) {
        this.receiveUser = receiveUser;
    }

    public String getOperateDate() {
        return this.operateDate;
    }

    public void setOperateDate(String operateDate) {
        this.operateDate = operateDate;
    }

    public Integer getOperateBatchBackCount() {
        return this.operateBatchBackCount;
    }

    public void setOperateBatchBackCount(Integer operateBatchBackCount) {
        this.operateBatchBackCount = operateBatchBackCount;
    }

    public String getFormOperateLogId() {
        return this.formOperateLogId;
    }

    public void setFormOperateLogId(String formOperateLogId) {
        this.formOperateLogId = formOperateLogId;
    }
}

