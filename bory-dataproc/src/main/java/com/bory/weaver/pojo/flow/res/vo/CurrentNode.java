
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class CurrentNode
implements Serializable {
    private String id;
    private String workflowId;
    private String requestId;
    private String parentNodeId;
    private String nodeName;
    private String nodeType;
    private String nodeAttr;
    private Integer nodeAttrCode;
    private String createTime;
    private String updateTime;
    private Long creator;
    private Integer deleteType;
    private String tenantKey;
    private Integer orderId;
    private String branchStartNodeId;
    private Integer createAllowAddOperator;
    private Integer createAllowAddNode;
    private Integer datasrc;
    private Integer isDied;
    private String sourceNodeid;
    private Integer isModifiable;
    private String groupid;
    private Integer source;
    private Integer publicAttr;
    private String publicSegmentId;
    private String publicNodeId;
    private String publicSegNodeId;

    public Integer getNodeAttrCode() {
        return this.nodeAttrCode;
    }

    public void setNodeAttrCode(Integer nodeAttrCode) {
        this.nodeAttrCode = nodeAttrCode;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getParentNodeId() {
        return this.parentNodeId;
    }

    public void setParentNodeId(String parentNodeId) {
        this.parentNodeId = parentNodeId;
    }

    public String getNodeName() {
        return this.nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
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

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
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

    public Integer getOrderId() {
        return this.orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public String getBranchStartNodeId() {
        return this.branchStartNodeId;
    }

    public void setBranchStartNodeId(String branchStartNodeId) {
        this.branchStartNodeId = branchStartNodeId;
    }

    public Integer getCreateAllowAddOperator() {
        return this.createAllowAddOperator;
    }

    public void setCreateAllowAddOperator(Integer createAllowAddOperator) {
        this.createAllowAddOperator = createAllowAddOperator;
    }

    public Integer getCreateAllowAddNode() {
        return this.createAllowAddNode;
    }

    public void setCreateAllowAddNode(Integer createAllowAddNode) {
        this.createAllowAddNode = createAllowAddNode;
    }

    public Integer getDatasrc() {
        return this.datasrc;
    }

    public void setDatasrc(Integer datasrc) {
        this.datasrc = datasrc;
    }

    public Integer getIsDied() {
        return this.isDied;
    }

    public void setIsDied(Integer isDied) {
        this.isDied = isDied;
    }

    public String getSourceNodeid() {
        return this.sourceNodeid;
    }

    public void setSourceNodeid(String sourceNodeid) {
        this.sourceNodeid = sourceNodeid;
    }

    public Integer getIsModifiable() {
        return this.isModifiable;
    }

    public void setIsModifiable(Integer isModifiable) {
        this.isModifiable = isModifiable;
    }

    public String getGroupid() {
        return this.groupid;
    }

    public void setGroupid(String groupid) {
        this.groupid = groupid;
    }

    public Integer getSource() {
        return this.source;
    }

    public void setSource(Integer source) {
        this.source = source;
    }

    public Integer getPublicAttr() {
        return this.publicAttr;
    }

    public void setPublicAttr(Integer publicAttr) {
        this.publicAttr = publicAttr;
    }

    public String getPublicSegmentId() {
        return this.publicSegmentId;
    }

    public void setPublicSegmentId(String publicSegmentId) {
        this.publicSegmentId = publicSegmentId;
    }

    public String getPublicNodeId() {
        return this.publicNodeId;
    }

    public void setPublicNodeId(String publicNodeId) {
        this.publicNodeId = publicNodeId;
    }

    public String getPublicSegNodeId() {
        return this.publicSegNodeId;
    }

    public void setPublicSegNodeId(String publicSegNodeId) {
        this.publicSegNodeId = publicSegNodeId;
    }
}

