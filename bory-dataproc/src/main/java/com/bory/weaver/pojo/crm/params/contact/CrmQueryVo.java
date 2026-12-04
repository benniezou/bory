
package com.bory.weaver.pojo.crm.params.contact;

import java.io.Serializable;
import java.util.List;

public class CrmQueryVo
implements Serializable {
    private Integer pageNo;
    private Integer pageSize;
    private String orderPropertyName;
    private String asc;
    private List<CrmQueryCondition> conditions;
    private String type;
    private String startTime;
    private String endTime;
    private String stageId;
    private String paymentType;
    private String paymentEntityType;
    private String entityId;
    private String entityName;

    public CrmQueryVo() {
    }

    public CrmQueryVo(Integer pageNo, Integer pageSize, String type, String startTime, String endTime) {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.type = type;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public CrmQueryVo(Integer pageNo, Integer pageSize, String orderPropertyName, String asc, List<CrmQueryCondition> conditions) {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.orderPropertyName = orderPropertyName;
        this.asc = asc;
        this.conditions = conditions;
    }

    public String getStageId() {
        return this.stageId;
    }

    public void setStageId(String stageId) {
        this.stageId = stageId;
    }

    public String getPaymentType() {
        return this.paymentType;
    }

    public void setPaymentType(String paymentType) {
        this.paymentType = paymentType;
    }

    public String getPaymentEntityType() {
        return this.paymentEntityType;
    }

    public void setPaymentEntityType(String paymentEntityType) {
        this.paymentEntityType = paymentEntityType;
    }

    public String getEntityId() {
        return this.entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getEntityName() {
        return this.entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return this.endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public String getOrderPropertyName() {
        return this.orderPropertyName;
    }

    public void setOrderPropertyName(String orderPropertyName) {
        this.orderPropertyName = orderPropertyName;
    }

    public String getAsc() {
        return this.asc;
    }

    public void setAsc(String asc) {
        this.asc = asc;
    }

    public List<CrmQueryCondition> getConditions() {
        return this.conditions;
    }

    public void setConditions(List<CrmQueryCondition> conditions) {
        this.conditions = conditions;
    }
}

