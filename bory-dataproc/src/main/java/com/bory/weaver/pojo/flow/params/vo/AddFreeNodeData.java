
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;

public class AddFreeNodeData
implements Serializable {
    private String nodeName;
    private String operatorIds;
    private Integer signType;
    private Integer isModifiable;
    private Integer nodeType;
    private String ccOperators;
    private Integer ccSignType;

    public String getNodeName() {
        return this.nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getOperatorIds() {
        return this.operatorIds;
    }

    public void setOperatorIds(String operatorIds) {
        this.operatorIds = operatorIds;
    }

    public Integer getSignType() {
        return this.signType;
    }

    public void setSignType(Integer signType) {
        this.signType = signType;
    }

    public Integer getIsModifiable() {
        return this.isModifiable;
    }

    public void setIsModifiable(Integer isModifiable) {
        this.isModifiable = isModifiable;
    }

    public Integer getNodeType() {
        return this.nodeType;
    }

    public void setNodeType(Integer nodeType) {
        this.nodeType = nodeType;
    }

    public String getCcOperators() {
        return this.ccOperators;
    }

    public void setCcOperators(String ccOperators) {
        this.ccOperators = ccOperators;
    }

    public Integer getCcSignType() {
        return this.ccSignType;
    }

    public void setCcSignType(Integer ccSignType) {
        this.ccSignType = ccSignType;
    }
}

