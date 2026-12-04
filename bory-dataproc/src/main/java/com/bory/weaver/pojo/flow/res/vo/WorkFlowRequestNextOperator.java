
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class WorkFlowRequestNextOperator
implements Serializable {
    private Long requestId;
    private Long workflowId;
    private Long linkId;
    private Integer freeLink;
    private String linkName;
    private Long srcNodeId;
    private Long nextNodeId;
    private String nextNodeName;
    private String nextNodeType;
    private String nextNodeAttr;
    private List<WorkFlowNextOperator> nextOperators;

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

    public Long getLinkId() {
        return this.linkId;
    }

    public void setLinkId(Long linkId) {
        this.linkId = linkId;
    }

    public Integer getFreeLink() {
        return this.freeLink;
    }

    public void setFreeLink(Integer freeLink) {
        this.freeLink = freeLink;
    }

    public String getLinkName() {
        return this.linkName;
    }

    public void setLinkName(String linkName) {
        this.linkName = linkName;
    }

    public Long getSrcNodeId() {
        return this.srcNodeId;
    }

    public void setSrcNodeId(Long srcNodeId) {
        this.srcNodeId = srcNodeId;
    }

    public Long getNextNodeId() {
        return this.nextNodeId;
    }

    public void setNextNodeId(Long nextNodeId) {
        this.nextNodeId = nextNodeId;
    }

    public String getNextNodeName() {
        return this.nextNodeName;
    }

    public void setNextNodeName(String nextNodeName) {
        this.nextNodeName = nextNodeName;
    }

    public String getNextNodeType() {
        return this.nextNodeType;
    }

    public void setNextNodeType(String nextNodeType) {
        this.nextNodeType = nextNodeType;
    }

    public String getNextNodeAttr() {
        return this.nextNodeAttr;
    }

    public void setNextNodeAttr(String nextNodeAttr) {
        this.nextNodeAttr = nextNodeAttr;
    }

    public List<WorkFlowNextOperator> getNextOperators() {
        return this.nextOperators;
    }

    public void setNextOperators(List<WorkFlowNextOperator> nextOperators) {
        this.nextOperators = nextOperators;
    }
}

