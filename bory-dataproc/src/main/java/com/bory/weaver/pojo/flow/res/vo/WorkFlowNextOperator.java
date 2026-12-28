
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class WorkFlowNextOperator
implements Serializable {
    private Long userId;
    private String userType;
    private Long agentUserId;
    private String signOrder;
    private Long arrivalRoundId;
    private Long formOperateLogId;
    private Long signGroup;
    private boolean autoApprove;
    private boolean agent;

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserType() {
        return this.userType;
    }

    public void setUserType(String userType) {
        this.userType = userType;
    }

    public Long getAgentUserId() {
        return this.agentUserId;
    }

    public void setAgentUserId(Long agentUserId) {
        this.agentUserId = agentUserId;
    }

    public String getSignOrder() {
        return this.signOrder;
    }

    public void setSignOrder(String signOrder) {
        this.signOrder = signOrder;
    }

    public Long getArrivalRoundId() {
        return this.arrivalRoundId;
    }

    public void setArrivalRoundId(Long arrivalRoundId) {
        this.arrivalRoundId = arrivalRoundId;
    }

    public Long getFormOperateLogId() {
        return this.formOperateLogId;
    }

    public void setFormOperateLogId(Long formOperateLogId) {
        this.formOperateLogId = formOperateLogId;
    }

    public Long getSignGroup() {
        return this.signGroup;
    }

    public void setSignGroup(Long signGroup) {
        this.signGroup = signGroup;
    }

    public boolean isAutoApprove() {
        return this.autoApprove;
    }

    public void setAutoApprove(boolean autoApprove) {
        this.autoApprove = autoApprove;
    }

    public boolean isAgent() {
        return this.agent;
    }

    public void setAgent(boolean agent) {
        this.agent = agent;
    }
}

