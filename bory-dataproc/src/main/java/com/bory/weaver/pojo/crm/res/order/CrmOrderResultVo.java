
package com.bory.weaver.pojo.crm.res.order;

import com.bory.weaver.pojo.crm.params.CrmCreator;
import com.bory.weaver.pojo.crm.params.order.CrmOrderEntityVo;
import com.bory.weaver.pojo.crm.res.order.vo.OrderDataDetail;
import com.bory.weaver.pojo.crm.res.order.vo.OrderTypeDataDetail;

import java.io.Serializable;
import java.util.List;

public class CrmOrderResultVo
extends CrmOrderEntityVo
implements Serializable {
    private String module;
    private CrmCreator creator;
    private String createTime;
    private String updateTime;
    private String deleteStatus;
    private String orderformNonReceiveMoney;
    private String orderformNonPayMoney;
    private String orderformExchangeRate;
    private String id;
    private String formDataId;
    private List<OrderDataDetail> dataDetails;
    private List<OrderTypeDataDetail> typeDataDetails;

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public CrmCreator getCreator() {
        return this.creator;
    }

    public void setCreator(CrmCreator creator) {
        this.creator = creator;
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

    public String getDeleteStatus() {
        return this.deleteStatus;
    }

    public void setDeleteStatus(String deleteStatus) {
        this.deleteStatus = deleteStatus;
    }

    public String getOrderformNonReceiveMoney() {
        return this.orderformNonReceiveMoney;
    }

    public void setOrderformNonReceiveMoney(String orderformNonReceiveMoney) {
        this.orderformNonReceiveMoney = orderformNonReceiveMoney;
    }

    public String getOrderformNonPayMoney() {
        return this.orderformNonPayMoney;
    }

    public void setOrderformNonPayMoney(String orderformNonPayMoney) {
        this.orderformNonPayMoney = orderformNonPayMoney;
    }

    public String getOrderformExchangeRate() {
        return this.orderformExchangeRate;
    }

    public void setOrderformExchangeRate(String orderformExchangeRate) {
        this.orderformExchangeRate = orderformExchangeRate;
    }

    @Override
    public String getId() {
        return this.id;
    }

    @Override
    public void setId(String id) {
        this.id = id;
    }

    public String getFormDataId() {
        return this.formDataId;
    }

    public void setFormDataId(String formDataId) {
        this.formDataId = formDataId;
    }

    public List<OrderDataDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<OrderDataDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public List<OrderTypeDataDetail> getTypeDataDetails() {
        return this.typeDataDetails;
    }

    public void setTypeDataDetails(List<OrderTypeDataDetail> typeDataDetails) {
        this.typeDataDetails = typeDataDetails;
    }
}

