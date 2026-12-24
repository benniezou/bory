
package com.bory.weaver.pojo.crm.res.order.vo;

import com.bory.weaver.pojo.crm.params.CrmCreator;

import java.io.Serializable;

public class PaymentInfo
implements Serializable {
    private String id;
    private CrmCreator creator;
    private String plannedNumber;
    private String stageId;
    private String entityId;
    private String entityName;
    private String plannedMoney;
    private String plannedTime;
    private String description;

    public String getEntityName() {
        return this.entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public CrmCreator getCreator() {
        return this.creator;
    }

    public void setCreator(CrmCreator creator) {
        this.creator = creator;
    }

    public String getPlannedNumber() {
        return this.plannedNumber;
    }

    public void setPlannedNumber(String plannedNumber) {
        this.plannedNumber = plannedNumber;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStageId() {
        return this.stageId;
    }

    public void setStageId(String stageId) {
        this.stageId = stageId;
    }

    public String getEntityId() {
        return this.entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getPlannedMoney() {
        return this.plannedMoney;
    }

    public void setPlannedMoney(String plannedMoney) {
        this.plannedMoney = plannedMoney;
    }

    public String getPlannedTime() {
        return this.plannedTime;
    }

    public void setPlannedTime(String plannedTime) {
        this.plannedTime = plannedTime;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}

